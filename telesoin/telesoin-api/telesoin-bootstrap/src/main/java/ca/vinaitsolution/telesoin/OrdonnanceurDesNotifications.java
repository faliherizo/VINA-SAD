package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.notification.LivrerLesNotifications;
import ca.vinaitsolution.telesoin.application.notification.RelireLesRecus;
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
    private final RelireLesRecus relire;

    public OrdonnanceurDesNotifications(LivrerLesNotifications livrer, RelireLesRecus relire) {
        this.livrer = livrer;
        this.relire = relire;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.notifications-delai-ms:30000}",
            fixedDelayString = "${telesoin.ordonnanceur.notifications-ms:10000}")
    @SchedulerLock(name = "livrer-les-notifications", lockAtMostFor = "PT5M")
    public void livrerCeQuiEstDu() {
        livrer.livrerCeQuiEstDu(ConfigurationNotifications.LOT);
    }

    /**
     * Relit les reçus de la passerelle mobile (ADR-0109) toutes les cinq minutes : la passerelle les prépare dans le
     * quart d'heure qui suit l'acceptation et les garde un jour; relire plus souvent n'avancerait rien.
     */
    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.recus-delai-ms:60000}",
            fixedDelayString = "${telesoin.ordonnanceur.recus-ms:300000}")
    @SchedulerLock(name = "relire-les-recus-de-livraison", lockAtMostFor = "PT5M")
    public void relireLesRecus() {
        relire.relire(ConfigurationNotifications.LOT_DE_RECUS);
    }
}
