package ca.vinaitsolution.telesoin.application.alerte;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.alerte.Alerte;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.alerte.Disposition;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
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
    private final Clock horloge;

    public TraiterAlerte(DepotAlertes depotAlertes, DepotOrganisation organisation, Clock horloge) {
        this.depotAlertes = depotAlertes;
        this.organisation = organisation;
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

    @Journalise(ActeJournalise.FERMER_ALERTE)
    public void fermer(ContexteAutorisation contexte, UUID identifiantAlerte,
                       Disposition disposition, String note) {
        Alerte alerte = charger(contexte, identifiantAlerte);
        alerte.fermer(disposition, note, contexte.identifiantUtilisateur(), horloge.instant());
        depotAlertes.enregistrer(alerte);
    }

    private Alerte charger(ContexteAutorisation contexte, UUID identifiantAlerte) {
        contexte.exigerPermission("telesurveillance.alertes.traiter", Role.ROLE_TS_INTERVENANT);
        Alerte alerte = depotAlertes.parIdentifiant(contexte, identifiantAlerte)
                .orElseThrow(() -> new RessourceIntrouvable("Alerte introuvable : " + identifiantAlerte));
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
            throw new AccesRefuse("Cette alerte relève d'une équipe dont vous n'êtes pas membre : votre rôle "
                    + "limite ce geste aux usagers de vos équipes.");
        }
    }
}
