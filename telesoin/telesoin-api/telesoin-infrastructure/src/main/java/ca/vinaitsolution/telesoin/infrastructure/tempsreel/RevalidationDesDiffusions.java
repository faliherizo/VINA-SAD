package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

/**
 * Revalide, à chaque diffusion sortante, le droit de son destinataire de la recevoir — et ferme la
 * connexion qui l'a perdu (ADR-0022).
 *
 * <p><strong>La faille.</strong> Les gardes de la voie montante ne voient que ce que le client
 * demande. Une connexion abonnée à un dossier n'a plus rien à demander : le courtier lui pousse chaque
 * message, chaque appel, chaque notification. Après la destruction ou la désactivation du compte, la
 * clôture de son établissement, le retrait du consentement d'un proche, la sortie de l'équipe, la
 * déconnexion ou l'expiration de la session HTTP, une connexion restée ouverte continuait donc de
 * <em>recevoir</em> le dossier qu'elle ne pouvait plus lire.
 *
 * <p><strong>La décision.</strong> Le droit est reposé au moment même de la remise, par les deux
 * questions de l'abonnement : la connexion est-elle encore en vigueur
 * ({@link IdentiteDeLaSessionStomp#exigerEnVigueur}) — session en cours, compte existant et actif,
 * établissement actif —, et peut-elle encore lire cette destination
 * ({@link AutorisationDesDestinations#exigerLaLecture}) — même cas d'utilisation que la lecture HTTP,
 * consentement et portée d'équipe compris. Plutôt qu'une fermeture déclenchée par chaque événement
 * qui retire un droit, dont la liste resterait ouverte — et dont chaque oubli serait une fuite —, la
 * revalidation ne dépend d'aucun événement : ce qui n'est plus permis n'est plus remis, quelle qu'en
 * soit la cause.
 *
 * <p><strong>Le refus ferme la connexion.</strong> Le message n'est pas remis : il est remplacé par une
 * trame ERROR adressée à la seule connexion visée, après laquelle le gestionnaire STOMP ferme la
 * WebSocket. La connexion ne reste pas ouverte à vide, et le client sait pourquoi elle tombe.
 *
 * <p>Une connexion inconnue du registre ({@link ConnexionsTempsReel}) ne reçoit rien : refus par
 * défaut. Les trames de service (CONNECTED, RECEIPT, battements, ERROR) ne portent aucune donnée et
 * passent.
 */
@Component
public class RevalidationDesDiffusions implements ChannelInterceptor {

    private static final Logger JOURNAL = LoggerFactory.getLogger(RevalidationDesDiffusions.class);

    private final ConnexionsTempsReel connexions;
    private final IdentiteDeLaSessionStomp identites;
    private final AutorisationDesDestinations destinations;

    public RevalidationDesDiffusions(ConnexionsTempsReel connexions, IdentiteDeLaSessionStomp identites,
                                     AutorisationDesDestinations destinations) {
        this.connexions = connexions;
        this.identites = identites;
        this.destinations = destinations;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel canal) {
        MessageHeaders entetes = message.getHeaders();
        if (SimpMessageHeaderAccessor.getMessageType(entetes) != SimpMessageType.MESSAGE) {
            return message;
        }
        String connexion = SimpMessageHeaderAccessor.getSessionId(entetes);
        try {
            UtilisateurTempsReel destinataire = connexions.de(connexion)
                    .orElseThrow(() -> new AccesRefuse("refus.infrastructure.tempsreel.connexion-temps-reel-inconnue",
                            "Connexion temps réel inconnue."));
            identites.exigerEnVigueur(destinataire);
            destinations.exigerLaLecture(destinataire, destinationDemandee(message));
            return message;
        } catch (AccesRefuse refus) {
            JOURNAL.info("Diffusion retenue et connexion temps réel {} fermée : {}", connexion, refus.getMessage());
            return fermeture(connexion, refus);
        }
    }

    /**
     * La destination sous la forme où le client s'y est abonné. Pour une file individuelle, le
     * courtier diffuse sur sa forme résolue ({@code /queue/...-user<connexion>}) et garde la forme
     * demandée ({@code /user/queue/...}) en en-tête natif — celui que le gestionnaire STOMP relit pour
     * la rendre au client : c'est elle que l'abonnement a autorisée.
     */
    private static String destinationDemandee(Message<?> message) {
        SimpMessageHeaderAccessor entetes = SimpMessageHeaderAccessor.wrap(message);
        String demandee = entetes.getFirstNativeHeader(SimpMessageHeaderAccessor.ORIGINAL_DESTINATION);
        String destination = demandee != null ? demandee : entetes.getDestination();
        return destination == null ? "" : destination;
    }

    private static Message<byte[]> fermeture(String connexion, AccesRefuse refus) {
        StompHeaderAccessor erreur = StompHeaderAccessor.create(StompCommand.ERROR);
        erreur.setMessage(refus.getMessage());
        erreur.setSessionId(connexion);
        erreur.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], erreur.getMessageHeaders());
    }
}
