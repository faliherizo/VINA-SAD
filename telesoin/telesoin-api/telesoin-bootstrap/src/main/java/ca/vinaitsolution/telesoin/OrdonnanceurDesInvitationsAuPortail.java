package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.application.partenaire.InviterLesPartenaires;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Invite chaque heure les partenaires qu'un avis nouveau attend sur leur portail (critère 8.6, ADR-0059).
 *
 * <p>L'heure, non le quart d'heure : une demande qui attend la réponse d'un partenaire se compte en heures, et une
 * invitation non remise — adresse rejetée — n'est retentée qu'au passage suivant, sans inonder le relais. Sous
 * verrou : avec plusieurs instances, une seule invite.
 */
@Component
public class OrdonnanceurDesInvitationsAuPortail {

    private static final Logger JOURNAL = LoggerFactory.getLogger(OrdonnanceurDesInvitationsAuPortail.class);

    private final InviterLesPartenaires inviter;

    public OrdonnanceurDesInvitationsAuPortail(InviterLesPartenaires inviter) {
        this.inviter = inviter;
    }

    @HorsCloisonnement(MotifDeContournement.ORDONNANCEUR)
    @Scheduled(initialDelayString = "${telesoin.ordonnanceur.invitations-delai-ms:600000}",
            fixedDelayString = "${telesoin.ordonnanceur.invitations-ms:3600000}")
    @SchedulerLock(name = "inviter-les-partenaires",
            lockAtLeastFor = "${telesoin.ordonnanceur.invitations-verrou:PT50M}", lockAtMostFor = "PT55M")
    public void inviterLesPartenaires() {
        int remises = inviter.executer();
        if (remises > 0) {
            JOURNAL.info("{} invitation(s) au portail partenaire remise(s) par courriel.", remises);
        }
    }
}
