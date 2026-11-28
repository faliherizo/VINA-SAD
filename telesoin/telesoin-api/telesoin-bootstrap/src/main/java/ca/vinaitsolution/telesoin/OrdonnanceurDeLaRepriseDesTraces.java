package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.planification.ReconstituerLesTraces;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Reprise planifiée des tracés manquants (critère 6.3, ADR-0144) : chaque heure, un lot borné par établissement actif,
 * jusqu'à ce qu'aucune route n'attende plus son tracé — un passage ne trouve alors plus rien, et ne coûte qu'une
 * lecture. Le premier passage attend une heure après le démarrage. Sous verrou en base (ADR-0049) : avec plusieurs
 * instances, une seule reprend; une reprise lancée en même temps par l'exploitation ne consigne rien deux fois.
 */
@Component
public class OrdonnanceurDeLaRepriseDesTraces {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDeLaRepriseDesTraces.class);

    private final ReconstituerLesTraces reprise;

    public OrdonnanceurDeLaRepriseDesTraces(ReconstituerLesTraces reprise) {
        this.reprise = reprise;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.reprise-des-traces-delai-ms:3600000}",
            fixedDelayString = "${telesoin.ordonnanceur.reprise-des-traces-ms:3600000}")
    @SchedulerLock(name = "reprendre-les-traces",
            lockAtLeastFor = "${telesoin.ordonnanceur.reprise-des-traces-verrou:PT50M}", lockAtMostFor = "PT55M")
    public void reprendreLesTraces() {
        int reconstitues = reprise.pourLOrdonnanceur();
        if (reconstitues > 0) {
            JOURNAL.info("{} tracé(s) de route reconstitué(s) par la reprise des tracés.", reconstitues);
        }
    }
}
