package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.planification.VeillerSurLaPlanification;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * La veille périodique de l'agenda (critère 6.7, ADR-0109) : un quart d'heure entre deux passages par défaut,
 * réglable par l'environnement. Elle lit les agendas de tous les établissements — d'où le contournement nommé du
 * cloisonnement, chaque lecture restant bornée à l'établissement de son contexte système — et sous le verrou des
 * tâches planifiées (ADR-0049) : avec plusieurs instances, une seule veille passe à la fois. L'idempotence de la
 * boîte d'envoi garantit qu'une anomalie ne s'annonce qu'une fois, quel que soit le nombre de passages.
 */
@Component
public class OrdonnanceurDeLaVeilleDePlanification {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDeLaVeilleDePlanification.class);

    private final VeillerSurLaPlanification veiller;

    public OrdonnanceurDeLaVeilleDePlanification(VeillerSurLaPlanification veiller) {
        this.veiller = veiller;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.veille-planification-delai-ms:120000}",
            fixedDelayString = "${telesoin.ordonnanceur.veille-planification-ms:900000}")
    @SchedulerLock(name = "veiller-sur-la-planification",
            lockAtLeastFor = "${telesoin.ordonnanceur.veille-planification-verrou:PT1M}", lockAtMostFor = "PT14M")
    public void veiller() {
        int deposees = veiller.veiller();
        if (deposees > 0) {
            JOURNAL.info("{} notification(s) d'anomalie de planification déposée(s) par la veille.", deposees);
        }
    }
}
