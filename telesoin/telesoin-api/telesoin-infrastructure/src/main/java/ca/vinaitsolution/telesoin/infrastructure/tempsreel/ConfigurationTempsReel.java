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
 *   <tr><td>{@code /topic/usagers/{id}/presence}</td><td>serveur → clients</td><td>Présence</td></tr>
 *   <tr><td>{@code /user/queue/refus}</td><td>serveur → client</td><td>Refus adressé au seul émetteur</td></tr>
 * </table>
 *
 * <p>La distinction entre {@code /topic} et {@code /user/queue} n'est pas cosmétique : un message
 * <strong>refusé</strong> — faute de consentement, ou parce que le suivi est clos — produit une
 * réponse sur la file individuelle et <em>rien</em> sur le fil. Confondre les deux ferait apparaître
 * aux autres participants un message que le serveur vient de rejeter.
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

    private final IdentiteDeLaSessionStomp identite;

    private final List<String> originesAutorisees;

    public ConfigurationTempsReel(IdentiteDeLaSessionStomp identite,
                                  @Value("${telesoin.tempsreel.origines:}") List<String> origines) {
        this.identite = identite;
        this.originesAutorisees = origines == null ? List.of()
                : origines.stream().map(String::trim).filter(valeur -> !valeur.isEmpty()).toList();
    }

    /**
     * Établit l'identité à la connexion.
     *
     * <p>Les en-têtes d'identité ne voyagent que sur la trame « CONNECT », une seule fois. Les
     * chercher au niveau de chaque message ne rend rien — sans erreur, ce qui rend le défaut
     * particulièrement long à diagnostiquer.
     */
    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(identite);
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
        StompWebSocketEndpointRegistration inscription = registre.addEndpoint(POINT_DE_TERMINAISON);
        if (!originesAutorisees.isEmpty()) {
            inscription.setAllowedOrigins(originesAutorisees.toArray(String[]::new));
        }
    }
}
