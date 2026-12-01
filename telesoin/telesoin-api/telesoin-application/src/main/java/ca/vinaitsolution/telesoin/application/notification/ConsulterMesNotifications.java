package ca.vinaitsolution.telesoin.application.notification;

import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.NotificationsRecues;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.Clock;
import java.time.Duration;
import java.util.List;

/**
 * Les notifications livrées dans l'application à la personne connectée, depuis sept jours (ADR-0095) : ce que la
 * zone de notifications montre à l'ouverture, avant que la voie temps réel n'apporte les suivantes. Chacun ne lit
 * que les siennes; leur texte est celui du sujet, sans renseignement de santé.
 */
public class ConsulterMesNotifications {

    static final Duration FENETRE = Duration.ofDays(7);

    private final NotificationsRecues recues;
    private final CalendrierDesEtablissements calendrier;

    public ConsulterMesNotifications(NotificationsRecues recues, CalendrierDesEtablissements calendrier) {
        this.recues = recues;
        this.calendrier = calendrier;
    }

    /** Une notification telle que la zone la montre; l'instant en heure locale de l'établissement. */
    public record VueNotification(String identifiant, String sujet, String titre, String corps, String lien,
                                  String le) {

        public static VueNotification de(NotificationPoussee notification, Clock horloge) {
            return new VueNotification(notification.identifiant().toString(), notification.sujet().name(),
                    notification.titre(), notification.corps(), notification.lien(),
                    notification.creeeLe().atZone(horloge.getZone()).toLocalDateTime().toString());
        }
    }

    public List<VueNotification> mesNotifications(ContexteAutorisation contexte) {
        exigerLePersonnel(contexte);
        Clock horloge = calendrier.horlogeDe(contexte.etablissement());
        return recues.livrees(contexte, contexte.identifiantUtilisateur(), Canal.APPLICATION,
                        horloge.instant().minus(FENETRE)).stream()
                .map(notification -> VueNotification.de(notification, horloge)).toList();
    }

    /** Les notifications s'adressent au personnel de l'établissement; un usager ou un proche n'en reçoit pas. */
    static void exigerLePersonnel(ContexteAutorisation contexte) {
        if (contexte.roles().stream().noneMatch(Role::consommeUneLicenceDIntervenant)) {
            throw new AccesRefuse("refus.application.notification.notifications-reservees-personnel-etablissement",
                    "Les notifications sont réservées au personnel de l'établissement.");
        }
    }
}
