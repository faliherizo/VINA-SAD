package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.journal.AncrerLeJournal;
import ca.vinaitsolution.telesoin.domain.journal.PeriodeDesTemoins;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Témoins externes du journal (Devis 16.14, ADR-0115) : à chaque période ({@code telesoin.journal.ancrage.periode},
 * de 5 à 60 minutes, un quart d'heure par défaut — ADR-0135), sous verrou en base, la tête de chaîne et la dernière
 * ancre d'épuration de chaque établissement partent au coffre. La période borne ce qu'une réécriture pourrait
 * atteindre sans témoin. Le verrou est tenu au moins quatre minutes, moins que la plus courte période : deux instances
 * ne déposent pas au même passage, et aucun passage n'est sauté.
 */
@Component
public class OrdonnanceurDesAncrages {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDesAncrages.class);

    private final AncrerLeJournal ancrer;

    /** La période, validée au démarrage : hors de ses bornes, l'application ne démarre pas. */
    public OrdonnanceurDesAncrages(AncrerLeJournal ancrer, PeriodeDesTemoins periode) {
        this.ancrer = ancrer;
        JOURNAL.info("Témoins du journal : dépôt toutes les {} minute(s).", periode.duree().toMinutes());
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.ancrages-delai-ms:300000}",
            fixedDelayString = "${telesoin.journal.ancrage.periode:PT15M}")
    @SchedulerLock(name = "ancrer-le-journal", lockAtMostFor = "PT50M",
            lockAtLeastFor = "${telesoin.ordonnanceur.ancrages-verrou:PT4M}")
    public void ancrerLeJournal() {
        AncrerLeJournal.Bilan bilan = ancrer.ancrerPourLOrdonnanceur();
        if (bilan.echecs() > 0) {
            JOURNAL.error("Témoins du journal : {} établissement(s) sans dépôt, repris au passage suivant.", bilan.echecs());
        } else if (bilan.temoins() > 0) {
            JOURNAL.info("Témoins du journal : {} présent(s) au coffre.", bilan.temoins());
        }
    }
}
