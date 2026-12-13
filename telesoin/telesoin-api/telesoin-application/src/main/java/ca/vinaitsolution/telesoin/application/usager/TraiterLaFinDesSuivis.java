package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotSuspensionsDeComptes;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.identite.SuspensionDeCompte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DelaiDeSuspensionApresLeSuivi;
import ca.vinaitsolution.telesoin.domain.usager.FinDuSuiviDuCompte;
import ca.vinaitsolution.telesoin.domain.usager.SuiviDeLaFiche;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Le compte de l'usager à la fin de son suivi, hors de toute requête (US-645, ADR-0244) : pour chaque compte d'usager
 * de l'établissement, la décision se prend au domaine ({@link FinDuSuiviDuCompte}) — suspendre quand le dernier épisode
 * est clos depuis le délai retenu (paramètre DYN-05, 30 jours par défaut), réactiver dès qu'un nouvel épisode s'ouvre —
 * et s'exécute par {@link SuspendreLeCompteDeLUsager}, journalisée. La cause d'une suspension est l'épisode clos.
 */
public class TraiterLaFinDesSuivis {

    private final Sources sources;
    private final SuspendreLeCompteDeLUsager suspendre;
    private final Clock horloge;

    /** Ce que le traitement lit. */
    public record Sources(DepotComptes comptes, DepotSuspensionsDeComptes suspensions, SuivisDesFiches suivis,
                          DelaisDeSuspensionApresLeSuivi delais) {
    }

    /** Ce qu'un passage a fait : les comptes suspendus et réactivés. */
    public record Bilan(int suspendus, int reactives) {
    }

    public TraiterLaFinDesSuivis(Sources sources, SuspendreLeCompteDeLUsager suspendre, Clock horloge) {
        this.sources = sources;
        this.suspendre = suspendre;
        this.horloge = horloge;
    }

    public Bilan traiter(IdentifiantEtablissement etablissement) {
        ContexteAutorisation systeme = ContexteAutorisation.systeme(etablissement);
        Passage passage = new Passage(systeme, sources.delais().retenu(etablissement), horloge.instant());
        List<FinDuSuiviDuCompte.Decision> appliquees = comptesDUsagers(systeme).stream()
                .map(compte -> appliquer(passage, compte)).toList();
        return new Bilan(compter(appliquees, FinDuSuiviDuCompte.Decision.SUSPENDRE),
                compter(appliquees, FinDuSuiviDuCompte.Decision.REACTIVER));
    }

    /** Le contexte, le délai et l'instant d'un passage. */
    private record Passage(ContexteAutorisation systeme, DelaiDeSuspensionApresLeSuivi delai, Instant maintenant) {
    }

    /** La décision appliquée à ce compte, ou {@code AUCUNE} si rien n'a changé. */
    private FinDuSuiviDuCompte.Decision appliquer(Passage passage, CompteUtilisateur compte) {
        Optional<IdentifiantUsager> usager = fiche(compte);
        if (usager.isEmpty()) {
            return FinDuSuiviDuCompte.Decision.AUCUNE;
        }
        SuiviDeLaFiche suivi = sources.suivis().suiviDe(passage.systeme(), usager.get());
        FinDuSuiviDuCompte.Decision decision = FinDuSuiviDuCompte.decider(etat(passage.systeme(), compte), suivi,
                passage.delai(), passage.maintenant());
        boolean touche = switch (decision) {
            case SUSPENDRE -> suspendre.suspendre(passage.systeme(), usager.get(), MotifDeSuspension.FIN_DU_SUIVI,
                    suivi.derniereCloture().orElseThrow().episode()).compteTouche();
            case REACTIVER -> suspendre.lever(passage.systeme(), usager.get(), MotifDeSuspension.FIN_DU_SUIVI,
                    Optional.empty()).compteTouche();
            case AUCUNE -> false;
        };
        return touche ? decision : FinDuSuiviDuCompte.Decision.AUCUNE;
    }

    private static int compter(List<FinDuSuiviDuCompte.Decision> appliquees, FinDuSuiviDuCompte.Decision decision) {
        return (int) appliquees.stream().filter(decision::equals).count();
    }

    private List<CompteUtilisateur> comptesDUsagers(ContexteAutorisation systeme) {
        return sources.comptes().deLEtablissement(systeme, systeme.etablissement()).stream()
                .filter(compte -> compte.roles().contains(Role.ROLE_TS_USAGER)).toList();
    }

    /** L'UUID de la fiche que porte le compte; un compte d'avant l'invitation (sans UUID) n'est pas de ce ressort. */
    private static Optional<IdentifiantUsager> fiche(CompteUtilisateur compte) {
        try {
            return Optional.of(IdentifiantUsager.de(compte.identifiantMetier()));
        } catch (IllegalArgumentException sansFiche) {
            return Optional.empty();
        }
    }

    private FinDuSuiviDuCompte.EtatDuCompte etat(ContexteAutorisation systeme, CompteUtilisateur compte) {
        if (compte.estActif()) {
            return FinDuSuiviDuCompte.EtatDuCompte.ACTIF;
        }
        List<SuspensionDeCompte> enVigueur = sources.suspensions().enVigueurDuCompte(systeme, compte.identifiant());
        boolean seulementLaFinDuSuivi = !enVigueur.isEmpty() && enVigueur.stream()
                .allMatch(suspension -> suspension.motif() == MotifDeSuspension.FIN_DU_SUIVI);
        return seulementLaFinDuSuivi ? FinDuSuiviDuCompte.EtatDuCompte.SUSPENDU_POUR_LA_FIN_DU_SUIVI
                : FinDuSuiviDuCompte.EtatDuCompte.AUTRE;
    }
}
