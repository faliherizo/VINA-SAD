package ca.vinaitsolution.telesoin.application.alerte;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.util.UUID;

/**
 * Traitement d'une alerte par un intervenant : consultation, prise en charge, escalade, fermeture.
 *
 * <p>Chaque opération exige la permission « telesurveillance.alertes.traiter » et vérifie que
 * l'alerte appartient à l'établissement du contexte. Le contexte d'autorisation est un paramètre de
 * méthode, jamais un état implicite : c'est ce qui rend l'oubli du contrôle impossible à écrire.
 *
 * <p><strong>Portée</strong> (FONC-T01). Qui ne tient la permission que d'un rôle limité à
 * l'équipe ne traite que les alertes dont l'équipe responsable le compte parmi ses membres. Une
 * alerte sans équipe responsable relève de tout l'établissement : elle lui reste fermée.
 */
public class TraiterAlerte {

    private static final String TRAITER = "telesurveillance.alertes.traiter";

    private final DepotAlertes depotAlertes;
    private final DepotOrganisation organisation;
    private final ConsulterLesReferentiels referentiels;
    private final Clock horloge;

    public TraiterAlerte(DepotAlertes depotAlertes, DepotOrganisation organisation,
                         ConsulterLesReferentiels referentiels, Clock horloge) {
        this.depotAlertes = depotAlertes;
        this.organisation = organisation;
        this.referentiels = referentiels;
        this.horloge = horloge;
    }

    @Journalise(ActeJournalise.CONSULTER_ALERTE)
    public void consulter(ContexteAutorisation contexte, UUID identifiantAlerte) {
        Alerte alerte = charger(contexte, identifiantAlerte);
        alerte.consulter(contexte.identifiantUtilisateur(), horloge.instant());
        depotAlertes.enregistrer(alerte);
    }

    @Journalise(ActeJournalise.PRENDRE_EN_CHARGE_ALERTE)
    public void prendreEnCharge(ContexteAutorisation contexte, UUID identifiantAlerte) {
        Alerte alerte = charger(contexte, identifiantAlerte);
        alerte.consulter(contexte.identifiantUtilisateur(), horloge.instant());
        alerte.prendreEnCharge(contexte.identifiantUtilisateur(), horloge.instant());
        depotAlertes.enregistrer(alerte);
    }

    @Journalise(ActeJournalise.ESCALADER_ALERTE)
    public void escalader(ContexteAutorisation contexte, UUID identifiantAlerte, String justification) {
        Alerte alerte = charger(contexte, identifiantAlerte);
        alerte.escalader(contexte.identifiantUtilisateur(), justification, horloge.instant());
        depotAlertes.enregistrer(alerte);
    }

    /**
     * Ferme l'alerte sur un motif du référentiel de l'établissement (FONC-T03).
     *
     * <p>L'alerte est chargée — permission et portée vérifiées — avant que le motif ne soit lu : un
     * refus d'accès ne dit rien des motifs de l'établissement. Un motif désactivé ne se choisit plus;
     * une alerte déjà fermée sur lui le garde.
     */
    @Journalise(ActeJournalise.FERMER_ALERTE)
    public void fermer(ContexteAutorisation contexte, UUID identifiantAlerte, UUID motif, String note) {
        Alerte alerte = charger(contexte, identifiantAlerte);
        alerte.fermer(referentiels.exigerActive(contexte.etablissement(), Alerte.REFERENTIEL_DU_MOTIF_DE_FERMETURE,
                motif), note, contexte.identifiantUtilisateur(), horloge.instant());
        depotAlertes.enregistrer(alerte);
    }

    private Alerte charger(ContexteAutorisation contexte, UUID identifiantAlerte) {
        contexte.exigerPermission("telesurveillance.alertes.traiter", Role.ROLE_TS_INTERVENANT);
        Alerte alerte = depotAlertes.parIdentifiant(contexte, identifiantAlerte)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.alerte.alerte-introuvable",
                        "Alerte introuvable : {{identifiantAlerte}}",
                        ParametreDeRefus.texte("identifiantAlerte", String.valueOf(identifiantAlerte))));
        contexte.exigerMemeEtablissement(alerte.etablissement());
        exigerLaPortee(contexte, alerte);
        return alerte;
    }

    private void exigerLaPortee(ContexteAutorisation contexte, Alerte alerte) {
        if (!contexte.estLimiteeALEquipe(TRAITER)) {
            return;
        }
        boolean deSonEquipe = alerte.equipeResponsable()
                .flatMap(equipe -> organisation.equipe(contexte, equipe))
                .filter(Equipe::estActive)
                .map(equipe -> equipe.compte(contexte.identifiantUtilisateur()))
                .orElse(false);
        if (!deSonEquipe) {
            throw new AccesRefuse("refus.application.alerte.alerte-releve-equipe-dont-vous-etes-membre",
                    "Cette alerte relève d'une équipe dont vous n'êtes pas membre : votre rôle "
                    + "limite ce geste aux usagers de vos équipes.");
        }
    }
}
