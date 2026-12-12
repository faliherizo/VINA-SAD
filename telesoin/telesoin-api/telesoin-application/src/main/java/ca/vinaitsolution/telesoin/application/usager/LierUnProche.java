package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.CompteDeProcheIntrouvable;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.ProcheDejaLie;
import ca.vinaitsolution.telesoin.domain.usager.ProcheLieIntrouvable;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

/**
 * Lier au dossier d'un usager le compte d'un proche aidant déjà ouvert dans l'établissement, ou l'en délier (US-642,
 * décision du 2026-12-12, ADR-0244). La liaison <em>est</em> le consentement de l'usager (ADR-0028) : le proche
 * n'accède qu'à ce que sa portée couvre, réévaluée à chaque requête, et la déliaison révoque ce consentement avec
 * effet immédiat. Aucun plafond : des parents séparés ont chacun leur compte et leur consentement, sans se voir.
 */
public class LierUnProche {

    private final Sources sources;
    private final Clock horloge;

    /** Ce que la liaison lit et écrit. */
    public record Sources(DepotUsagers usagers, DepotComptes comptes, DepotConsentements consentements,
                          ConsulterLesReferentiels referentiels) {
    }

    /** Le compte choisi, par son identifiant de connexion, et la portée que l'usager lui accorde. */
    public record CommandeLiaison(String identifiant, boolean consultation, boolean saisie, boolean notifications) {
    }

    public LierUnProche(Sources sources, Clock horloge) {
        this.sources = sources;
        this.horloge = horloge;
    }

    @Journalise(ActeJournalise.LIER_UN_PROCHE)
    public UUID lier(ContexteAutorisation contexte, IdentifiantUsager usager, CommandeLiaison commande) {
        AccesAuPortail.exigerLesPermissionsDeLiaison(contexte);
        AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        PorteeConsentement portee = new PorteeConsentement(commande.consultation(), commande.saisie(),
                commande.notifications());
        CompteUtilisateur proche = compteDeProche(contexte, commande.identifiant());
        Instant maintenant = horloge.instant();
        exigerNonLie(contexte, usager, proche.identifiantMetier(), maintenant);
        Consentement consentement = Consentement.accorder(usager, contexte.etablissement(),
                new Consentement.Beneficiaire(proche.identifiantMetier(), ProchesAidantsDuReferentiel.premierActif(
                        sources.referentiels(), contexte.etablissement()), portee),
                maintenant, contexte.identifiantUtilisateur());
        sources.consentements().enregistrer(consentement);
        return consentement.identifiant();
    }

    @Journalise(ActeJournalise.DELIER_UN_PROCHE)
    public void delier(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        AccesAuPortail.exigerLesPermissionsDeLiaison(contexte);
        Consentement consentement = sources.consentements().parIdentifiant(contexte, identifiant)
                .filter(trouve -> trouve.usager().equals(usager))
                .filter(trouve -> trouve.etablissement().equals(contexte.etablissement()))
                .filter(trouve -> ProchesAidantsDuReferentiel.estProcheAidant(sources.referentiels()
                        .resolveur(contexte.etablissement(), Consentement.REFERENTIEL_DU_TYPE_DE_BENEFICIAIRE)
                        .apply(trouve.typeBeneficiaire())))
                .filter(trouve -> trouve.estActifA(horloge.instant()))
                .orElseThrow(ProcheLieIntrouvable::new);
        consentement.revoquer(null, horloge.instant());
        sources.consentements().enregistrer(consentement);
    }

    /** Un compte actif de proche aidant de l'établissement : jamais un compte du personnel, ni d'ailleurs. */
    private CompteUtilisateur compteDeProche(ContexteAutorisation contexte, String identifiant) {
        return sources.comptes().deLEtablissement(contexte, contexte.etablissement()).stream()
                .filter(compte -> compte.identifiant().equals(identifiant))
                .filter(compte -> compte.estActif() && compte.roles().contains(Role.ROLE_TS_PROCHE))
                .findFirst().orElseThrow(CompteDeProcheIntrouvable::new);
    }

    private void exigerNonLie(ContexteAutorisation contexte, IdentifiantUsager usager, String beneficiaire,
                              Instant maintenant) {
        boolean dejaLie = sources.consentements().deLUsager(contexte, usager).stream()
                .anyMatch(consentement -> consentement.beneficiaire().equals(beneficiaire)
                        && consentement.estActifA(maintenant));
        if (dejaLie) {
            throw new ProcheDejaLie();
        }
    }
}
