package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.journal.AncrerLeJournal;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Témoins externes du journal (Devis 16.14, ADR-0115) : chaque heure, sous verrou en base, la tête de chaîne et la
 * dernière ancre d'épuration de chaque établissement partent au coffre. La période borne ce qu'une réécriture
 * pourrait atteindre sans témoin.
 */
@Component
public class OrdonnanceurDesAncrages {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDesAncrages.class);

    private final AncrerLeJournal ancrer;

    public OrdonnanceurDesAncrages(AncrerLeJournal ancrer) {
        this.ancrer = ancrer;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.ancrages-delai-ms:300000}",
            fixedDelayString = "${telesoin.ordonnanceur.ancrages-ms:3600000}")
    @SchedulerLock(name = "ancrer-le-journal", lockAtMostFor = "PT50M",
            lockAtLeastFor = "${telesoin.ordonnanceur.ancrages-verrou:PT45M}")
    public void ancrerLeJournal() {
        AncrerLeJournal.Bilan bilan = ancrer.ancrerPourLOrdonnanceur();
        if (bilan.echecs() > 0) {
            JOURNAL.error("Témoins du journal : {} établissement(s) sans dépôt, repris au passage suivant.", bilan.echecs());
        } else if (bilan.temoins() > 0) {
            JOURNAL.info("Témoins du journal : {} présent(s) au coffre.", bilan.temoins());
        }
    }
}
