package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.StompWebSocketEndpointRegistration;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * Transport temps réel : WebSocket et protocole STOMP (section 10.6 de l'avis).
 *
 * <p>Destinations retenues :
 *
 * <table>
 *   <caption>Destinations STOMP</caption>
 *   <tr><th>Destination</th><th>Sens</th><th>Usage</th></tr>
 *   <tr><td>{@code /app/usagers/{id}/messages}</td><td>client → serveur</td><td>Émission d'un message</td></tr>
 *   <tr><td>{@code /topic/usagers/{id}/messages}</td><td>serveur → clients</td><td>Diffusion du fil</td></tr>
 *   <tr><td>{@code /topic/usagers/{id}/appels}</td><td>serveur → clients</td><td>Signalisation d'appel</td></tr>
 *   <tr><td>{@code /topic/usagers/{id}/notifications}</td><td>serveur → clients</td><td>Notifications</td></tr>
 *   <tr><td>{@code /user/queue/refus}</td><td>serveur → client</td><td>Refus adressé au seul émetteur</td></tr>
 * </table>
 *
 * <p>La distinction entre {@code /topic} et {@code /user/queue} n'est pas cosmétique : un message
 * <strong>refusé</strong> — faute de consentement, ou parce que le suivi est clos — produit une
 * réponse sur la file individuelle et <em>rien</em> sur le fil. Confondre les deux ferait apparaître
 * aux autres participants un message que le serveur vient de rejeter.
 *
 * <p><strong>Qui entre, et où.</strong> L'identité est celle de la session HTTP qui ouvre la poignée
 * de main ({@link PoigneeDeMainAuthentifiee}); chaque demande relit son compte
 * ({@link IdentiteDeLaSessionStomp}); un abonnement se décide comme la lecture du dossier, et seul
 * {@code /app} reçoit des envois ({@link AutorisationDesDestinations}). ADR-0022 retrace la faille
 * que ces trois gardes ferment.
 *
 * <p><strong>Le courtier est en mémoire.</strong> Il convient à un pilote de 400 usagers sur une
 * seule instance ; il ne convient pas à plusieurs instances, où deux participants connectés à des
 * nœuds différents ne se verraient pas. Le passage à un courtier externe est une décision
 * d'exploitation, pas une réécriture : seule cette classe change.
 */
@Configuration
@EnableWebSocketMessageBroker
public class ConfigurationTempsReel implements WebSocketMessageBrokerConfigurer {

    /** Préfixe des destinations traitées par les méthodes annotées. */
    public static final String PREFIXE_APPLICATION = "/app";

    /** Préfixe des destinations de diffusion. */
    public static final String PREFIXE_DIFFUSION = "/topic";

    /** Préfixe des destinations individuelles — support de la séparation refus / diffusion. */
    public static final String PREFIXE_INDIVIDUEL = "/user";

    /** Point de terminaison de la poignée de main. */
    public static final String POINT_DE_TERMINAISON = "/ws/telesoin";

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registre) {
        registre.enableSimpleBroker(PREFIXE_DIFFUSION, "/queue");
        registre.setApplicationDestinationPrefixes(PREFIXE_APPLICATION);
        registre.setUserDestinationPrefix(PREFIXE_INDIVIDUEL);
    }

    private final PoigneeDeMainAuthentifiee poigneeDeMain;
    private final IdentiteDeLaSessionStomp identite;
    private final AutorisationDesDestinations destinations;
    private final RevalidationDesDiffusions diffusions;

    private final List<String> originesAutorisees;

    public ConfigurationTempsReel(PoigneeDeMainAuthentifiee poigneeDeMain, IdentiteDeLaSessionStomp identite,
                                  AutorisationDesDestinations destinations, RevalidationDesDiffusions diffusions,
                                  @Value("${telesoin.tempsreel.origines:}") List<String> origines) {
        this.poigneeDeMain = poigneeDeMain;
        this.identite = identite;
        this.destinations = destinations;
        this.diffusions = diffusions;
        this.originesAutorisees = origines == null ? List.of()
                : origines.stream().map(String::trim).filter(valeur -> !valeur.isEmpty()).toList();
    }

    /**
     * L'identité d'abord, l'autorisation ensuite : l'ordre d'inscription est l'ordre d'exécution, et
     * décider d'un abonnement pour un compte détruit serait déjà de trop.
     */
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(identite, destinations);
    }

    /**
     * Un abonnement accordé ne vaut pas pour toujours : chaque diffusion revalide le droit de son
     * destinataire, et ferme la connexion qui l'a perdu (ADR-0022).
     */
    @Override
    public void configureClientOutboundChannel(ChannelRegistration registration) {
        registration.interceptors(diffusions);
    }

    /**
     * Déclare la voie montante, et les origines admises à s'y connecter.
     *
     * <p>La vérification implicite « même origine » ne convient pas derrière un relais : le serveur
     * ne voit que le nom d'hôte interne, sans le port public, tandis que le navigateur annonce
     * l'adresse qu'il a réellement demandée. Les deux ne coïncident jamais, et la poignée de main
     * est refusée — sur une installation parfaitement saine. La messagerie basculait alors en mode
     * dégradé, et le diagnostic pointait vers le réseau de l'usager plutôt que vers la
     * configuration.
     *
     * <p>Les origines sont donc <strong>déclarées</strong>, comme l'est déjà l'origine du serveur
     * média dans la politique de contenu. Aucune valeur par défaut permissive : une liste vide
     * conserve la vérification « même origine », de sorte qu'une configuration oubliée se traduit
     * par un refus visible, jamais par une ouverture silencieuse.
     */
    @Override
    public void registerStompEndpoints(StompEndpointRegistry registre) {
        StompWebSocketEndpointRegistration inscription = registre.addEndpoint(POINT_DE_TERMINAISON)
                .setHandshakeHandler(poigneeDeMain)
                .addInterceptors(poigneeDeMain);
        if (!originesAutorisees.isEmpty()) {
            inscription.setAllowedOrigins(originesAutorisees.toArray(String[]::new));
        }
    }
}
