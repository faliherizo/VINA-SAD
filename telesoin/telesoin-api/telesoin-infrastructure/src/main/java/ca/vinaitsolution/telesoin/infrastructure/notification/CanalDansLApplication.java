package ca.vinaitsolution.telesoin.infrastructure.notification;

import ca.vinaitsolution.telesoin.application.notification.ConsulterMesNotifications.VueNotification;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.CanalDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.SimpMessageSendingOperations;

/**
 * Le canal dans l'application (ADR-0095) : la notification part sur la file individuelle temps réel de son
 * destinataire ({@code /user/queue/notifications}, voie STOMP de l'ADR-0022), où la zone de notifications de l'écran
 * la reçoit. Une personne qui n'a pas d'écran ouvert la lira à l'ouverture : la livraison est la remise à la voie, et
 * la notification livrée reste lisible sept jours.
 */
public class CanalDansLApplication implements CanalDeNotification {

    /** File individuelle des notifications, telle que le client s'y abonne sous le préfixe {@code /user}. */
    public static final String FILE_DES_NOTIFICATIONS = "/queue/notifications";

    private final SimpMessageSendingOperations messagerie;
    private final CalendrierDesEtablissements calendrier;

    public CanalDansLApplication(SimpMessageSendingOperations messagerie, CalendrierDesEtablissements calendrier) {
        this.messagerie = messagerie;
        this.calendrier = calendrier;
    }

    @Override
    public Canal canal() {
        return Canal.APPLICATION;
    }

    @Override
    public ResultatDeLivraison livrer(NotificationPoussee notification) {
        try {
            messagerie.convertAndSendToUser(notification.destinataire(), FILE_DES_NOTIFICATIONS,
                    VueNotification.de(notification, calendrier.horlogeDe(notification.etablissement())));
            return new ResultatDeLivraison.Livree("Remise à la voie temps réel; relue à l'ouverture de l'application.");
        } catch (MessagingException panne) {
            return new ResultatDeLivraison.EchecTemporaire("Voie temps réel indisponible.");
        }
    }
}
