package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.application.debit.ConsommerUnQuota;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Oublie chaque minute les fenêtres de quota closes (Devis 19.2, ADR-0049).
 *
 * <p>Une fenêtre close ne sert plus à rien : la garder ferait seulement grossir le compteur, en
 * mémoire comme en base. Sous verrou, comme toute tâche planifiée : avec plusieurs instances, une
 * seule fait le ménage.
 */
@Component
public class OrdonnanceurDesCompteursDeDebit {

    private final ConsommerUnQuota quotas;

    public OrdonnanceurDesCompteursDeDebit(ConsommerUnQuota quotas) {
        this.quotas = quotas;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(fixedDelayString = "${telesoin.ordonnanceur.compteurs-ms:60000}")
    @SchedulerLock(name = "oublier-les-fenetres-de-quota-closes",
            lockAtLeastFor = "${telesoin.ordonnanceur.compteurs-verrou:PT50S}")
    public void oublierLesFenetresCloses() {
        quotas.oublierLesFenetresCloses();
    }
}
