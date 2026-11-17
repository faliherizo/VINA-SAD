package ca.vinaitsolution.telesoin.application.journal;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Instant;
import java.util.function.Consumer;

/**
 * FONC-S02 (Contrat 10.12.02, 10.23.03 d) v)) — l'organisme obtient le journal « sur demande »,
 * sans intervention du fournisseur : l'établissement l'exporte lui-même, sur une période.
 *
 * <p>Les entrées sont remises une à une à la destination, par lots lus en base : un export de
 * plusieurs mois ne tient jamais en mémoire. La période et la permission sont celles de la
 * consultation — on n'emporte que ce qu'on a le droit de lire. L'export est journalisé, distinctement
 * de la consultation : un journal qui quitte la plateforme doit dire qui l'a emporté.
 */
public class ExporterLeJournal {

    /** Le plafond de la pagination : le moins d'allers-retours possible vers la base. */
    static final int TAILLE_DU_LOT = Pagination.TAILLE_MAXIMALE;

    private final DepotJournal depot;
    private final PeriodeDuJournal periode;

    public ExporterLeJournal(DepotJournal depot, ParametresDEtablissement parametres, Clock horloge) {
        this.depot = depot;
        this.periode = new PeriodeDuJournal(parametres, horloge);
    }

    /** Rend le nombre d'entrées remises à la destination. */
    @Journalise(ActeJournalise.EXPORTER_LE_JOURNAL)
    public long executer(ContexteAutorisation contexte, Instant depuis, Instant jusqua,
                         Consumer<ConsulterLeJournal.VueEntree> destination) {
        contexte.exigerPermission("plateforme.journal.consulter", Role.ROLE_TS_ADMINISTRATION,
                Role.ROLE_TS_PILOTAGE);
        PeriodeDuJournal.Bornes bornes = periode.resoudre(contexte, depuis, jusqua);
        long remises = 0;
        Pagination lot = new Pagination(0, TAILLE_DU_LOT);
        Page<EntreeJournal> page;
        do {
            page = depot.consulter(contexte, bornes.debut(), bornes.fin(), lot);
            page.elements().stream().map(ConsulterLeJournal::versVue).forEach(destination);
            remises += page.elements().size();
            lot = lot.suivante();
        } while (page.aUnePageSuivante());
        return remises;
    }
}
