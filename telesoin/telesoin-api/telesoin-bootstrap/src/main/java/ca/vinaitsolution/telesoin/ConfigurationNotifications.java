package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.notification.ConsulterMesNotifications;
import ca.vinaitsolution.telesoin.application.notification.EmettreDesNotifications;
import ca.vinaitsolution.telesoin.application.notification.EnregistrerMonAppareil;
import ca.vinaitsolution.telesoin.application.notification.LivrerLesNotifications;
import ca.vinaitsolution.telesoin.application.notification.PreferencesDeDiffusionDeLEtablissement;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.CanalDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.DepotJetonsDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.NotificationsRecues;
import ca.vinaitsolution.telesoin.domain.notification.PolitiqueDeReprise;
import ca.vinaitsolution.telesoin.infrastructure.notification.CanalDansLApplication;
import ca.vinaitsolution.telesoin.infrastructure.notification.CanalExpoPush;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.SimpMessageSendingOperations;

/**
 * Notifications poussées (critères 6.5 et 6.7, ADR-0095) : boîte d'envoi, relais et canaux. Le canal dans
 * l'application est toujours offert; le canal mobile l'est quand l'environnement nomme une passerelle. Ce qui part
 * par quel canal est un paramètre de l'établissement (module « plateforme »), jamais une condition du code.
 */
@Configuration
public class ConfigurationNotifications {

    /** Envois livrés au plus par passage du relais. */
    static final int LOT = 100;

    @Bean
    public EmettreDesNotifications emettreDesNotifications(BoiteDEnvoi boite, ParametresDEtablissement parametres) {
        return new EmettreDesNotifications(boite, new PreferencesDeDiffusionDeLEtablissement(parametres),
                UUID::randomUUID);
    }

    @Bean
    public LivrerLesNotifications livrerLesNotifications(BoiteDEnvoi boite, SimpMessageSendingOperations messagerie,
                                                         ParametresDEtablissement calendrier,
                                                         DepotJetonsDAppareil appareils, Clock horloge,
                                                         @Value("${telesoin.notifications.expo.adresse:}") String expo,
                                                         @Value("${telesoin.notifications.expo.jeton-d-acces:}")
                                                         String jeton) {
        List<CanalDeNotification> canaux = new ArrayList<>(List.of(new CanalDansLApplication(messagerie, calendrier)));
        canalMobile(expo, jeton, appareils).ifPresent(canaux::add);
        return new LivrerLesNotifications(boite, canaux, PolitiqueDeReprise.PAR_DEFAUT, horloge);
    }

    /** Le canal mobile, si l'environnement nomme une passerelle. */
    static Optional<CanalDeNotification> canalMobile(String adresse, String jeton, DepotJetonsDAppareil appareils) {
        if (adresse == null || adresse.isBlank()) {
            return Optional.empty();
        }
        return Optional.of(new CanalExpoPush(URI.create(adresse.strip()),
                Optional.ofNullable(jeton).filter(valeur -> !valeur.isBlank()),
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build(), appareils));
    }

    @Bean
    public ConsulterMesNotifications consulterMesNotifications(NotificationsRecues recues,
                                                               ParametresDEtablissement calendrier) {
        return new ConsulterMesNotifications(recues, calendrier);
    }

    @Bean
    public EnregistrerMonAppareil enregistrerMonAppareil(DepotJetonsDAppareil appareils,
                                                         ParametresDEtablissement calendrier) {
        return new EnregistrerMonAppareil(appareils, calendrier);
    }
}
