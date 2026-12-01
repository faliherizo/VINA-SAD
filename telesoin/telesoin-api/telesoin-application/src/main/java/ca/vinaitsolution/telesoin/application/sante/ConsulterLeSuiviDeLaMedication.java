package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;

/**
 * Lire la médication en SAD d'un usager (addenda 1, Q40; ADR-0176) : les administrations consignées et le suivi
 * infirmier, avec les médicaments du profil et les listes de l'établissement.
 *
 * <p>Une lecture du personnel soignant : elle exige la consultation du dossier — comme la chronologie — en plus du
 * titre d'accès et de la portée d'équipe. Chaque lecture est journalisée, l'usager nommé.
 */
public class ConsulterLeSuiviDeLaMedication {

    static final String CONSULTER = "dossier-sante.dossier.consulter";

    private final SourcesDuSuiviDeLaMedication sources;
    private final LectureDuSuiviDeLaMedication lecture;

    public ConsulterLeSuiviDeLaMedication(SourcesDuSuiviDeLaMedication sources) {
        this.sources = sources;
        this.lecture = new LectureDuSuiviDeLaMedication(sources);
    }

    @Journalise(ActeJournalise.CONSULTER_LE_SUIVI_DE_LA_MEDICATION)
    public VueDuSuiviDeLaMedication lire(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        sources.portee().exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);
        return lecture.vue(contexte, usager);
    }
}
