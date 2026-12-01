package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.identite.AccesLocalAutorise;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.MotifDAccesLocal;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * Inventaire des comptes autorisés à se connecter par mot de passe local quand l'établissement
 * exige la connexion institutionnelle (devis 18.3, 18.6, 18.10, 18.11; ADR-0025).
 *
 * <p>Tenu par l'exploitation, comme le fournisseur lui-même : soustraire un compte à la
 * connexion institutionnelle, c'est ouvrir une seconde porte, et l'établissement ne doit pas pouvoir
 * se l'ouvrir seul. Chaque geste est versé au journal de l'établissement visé, et chaque
 * autorisation porte sa date de revue — la double approbation de 18.10 relève de la procédure PAM,
 * hors de ce lot.
 */
public class GererLesAccesLocaux {

    private final DepotAccesLocaux accesLocaux;
    private final DepotComptes comptes;
    private final DepotEtablissements etablissements;
    private final Clock horloge;

    public GererLesAccesLocaux(DepotAccesLocaux accesLocaux, DepotComptes comptes,
                               DepotEtablissements etablissements, Clock horloge) {
        this.accesLocaux = accesLocaux;
        this.comptes = comptes;
        this.etablissements = etablissements;
        this.horloge = horloge;
    }

    public record Autorisation(String compte, MotifDAccesLocal motif, String justification, LocalDate revoirAvant) {
    }

    /** @param enVigueur faux une fois la date de revue passée : l'exception ne dispense plus de rien */
    public record VueAccesLocal(String compte, MotifDAccesLocal motif, String justification, String autorisePar,
                                Instant autoriseLe, Instant revoirAvant, boolean enVigueur) {
    }

    public List<VueAccesLocal> lister(ContexteAutorisation contexte, String code) {
        IdentifiantEtablissement etablissement = etablissementInscrit(contexte, code);
        Instant maintenant = horloge.instant();
        return accesLocaux.deLEtablissement(etablissement).stream()
                .sorted(Comparator.comparing(AccesLocalAutorise::revoirAvant))
                .map(acces -> vue(acces, maintenant))
                .toList();
    }

    @Journalise(ActeJournalise.ADMINISTRER_LES_ACCES_LOCAUX)
    public VueAccesLocal autoriser(ContexteAutorisation contexte, @EtablissementVise String code,
                                   Autorisation autorisation) {
        IdentifiantEtablissement etablissement = etablissementInscrit(contexte, code);
        if (autorisation == null || autorisation.compte() == null || autorisation.revoirAvant() == null) {
            throw new RegleMetierViolee("refus.application.identite.autorisation-nomme-son-compte-sa-date-revue",
                    "Une autorisation nomme son compte et sa date de revue.");
        }
        String compte = autorisation.compte().trim().toLowerCase();
        boolean deLEtablissement = comptes.parIdentifiantDeConnexion(compte)
                .filter(trouve -> trouve.etablissement().equals(etablissement)).isPresent();
        if (!deLEtablissement) {
            throw new RessourceIntrouvable("refus.application.identite.aucun-compte-etablissement",
                    "Aucun compte « {{compte}} » dans cet établissement.",
                    ParametreDeRefus.texte("compte", String.valueOf(compte)));
        }
        Instant maintenant = horloge.instant();
        AccesLocalAutorise acces = new AccesLocalAutorise(etablissement, compte, autorisation.motif(),
                autorisation.justification(), contexte.identifiantUtilisateur(), maintenant,
                autorisation.revoirAvant().atStartOfDay(horloge.getZone()).toInstant());
        accesLocaux.enregistrer(acces);
        return vue(acces, maintenant);
    }

    @Journalise(ActeJournalise.ADMINISTRER_LES_ACCES_LOCAUX)
    public void retirer(ContexteAutorisation contexte, @EtablissementVise String code, String compte) {
        IdentifiantEtablissement etablissement = etablissementInscrit(contexte, code);
        String vise = compte == null ? "" : compte.trim().toLowerCase();
        if (accesLocaux.de(etablissement, vise).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.identite.aucun-acces-local-autorise",
                    "Aucun accès local autorisé pour « {{vise}} ».",
                    ParametreDeRefus.texte("vise", String.valueOf(vise)));
        }
        accesLocaux.retirer(etablissement, vise, contexte.identifiantUtilisateur(), horloge.instant());
    }

    private IdentifiantEtablissement etablissementInscrit(ContexteAutorisation contexte, String code) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.identite.aucun-etablissement-inscrit-sous-code",
                    "Aucun établissement inscrit sous le code « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return etablissement;
    }

    private static VueAccesLocal vue(AccesLocalAutorise acces, Instant maintenant) {
        return new VueAccesLocal(acces.compte(), acces.motif(), acces.justification(), acces.autorisePar(),
                acces.autoriseLe(), acces.revoirAvant(), acces.estEnVigueurA(maintenant));
    }
}
