package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.notification.LivrerLesNotifications;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Relais de la boîte d'envoi des notifications (ADR-0095) : toutes les dix secondes, il livre ce qui est dû, de tous
 * les établissements — d'où le contournement nommé du cloisonnement. Sous le verrou des tâches planifiées
 * (ADR-0049) : avec plusieurs instances, un seul relais passe à la fois, et un envoi ne part pas deux fois.
 */
@Component
public class OrdonnanceurDesNotifications {

    private final LivrerLesNotifications livrer;

    public OrdonnanceurDesNotifications(LivrerLesNotifications livrer) {
        this.livrer = livrer;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.notifications-delai-ms:30000}",
            fixedDelayString = "${telesoin.ordonnanceur.notifications-ms:10000}")
    @SchedulerLock(name = "livrer-les-notifications", lockAtMostFor = "PT5M")
    public void livrerCeQuiEstDu() {
        livrer.livrerCeQuiEstDu(ConfigurationNotifications.LOT);
    }
}
