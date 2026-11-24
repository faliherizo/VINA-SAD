package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.application.conservation.EpurerSelonLeCalendrier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Épuration planifiée (critère 16.19 du Devis, ADR-0036) : chaque jour, propose dans chaque
 * établissement actif ce qui est échu au calendrier de conservation.
 *
 * <p>Il propose, il ne détruit jamais : la destruction n'a lieu qu'à l'approbation d'une personne de
 * l'administration de l'établissement. Le premier passage attend une heure après le démarrage, pour
 * qu'un redémarrage ne multiplie pas les propositions ni ne gêne les essais. Le passage est pris sous
 * un verrou en base (ADR-0049) : avec plusieurs instances, une seule propose, une fois par jour.
 */
@Component
public class OrdonnanceurDesEpurations {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDesEpurations.class);

    private final EpurerSelonLeCalendrier epurer;

    public OrdonnanceurDesEpurations(EpurerSelonLeCalendrier epurer) {
        this.epurer = epurer;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.epurations-delai-ms:3600000}",
            fixedDelayString = "${telesoin.ordonnanceur.epurations-ms:86400000}")
    @SchedulerLock(name = "proposer-les-epurations", lockAtMostFor = "PT23H",
            lockAtLeastFor = "${telesoin.ordonnanceur.epurations-verrou:PT22H}")
    public void proposerLesEpurations() {
        int proposees = epurer.proposerPourLOrdonnanceur();
        if (proposees > 0) {
            JOURNAL.info("{} proposition(s) d'épuration faite(s) : à approuver par l'administration.", proposees);
        }
    }
}
