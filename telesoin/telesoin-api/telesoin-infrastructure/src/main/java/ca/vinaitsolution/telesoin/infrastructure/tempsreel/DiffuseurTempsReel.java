package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import java.util.Map;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;

/**
 * Diffusion des événements temps réel vers les clients connectés.
 *
 * <p>Trois destinations, et une règle : ce qui est <strong>refusé</strong> ne part jamais sur le
 * fil de diffusion. Un message rejeté faute de consentement, ou parce que le suivi est clos, revient
 * à son seul émetteur sur sa file individuelle. Confondre les deux ferait apparaître aux autres
 * participants un message que le serveur vient de rejeter.
 *
 * <p>La diffusion est un <strong>effet de bord de l'écriture, jamais sa condition</strong> : un
 * message est d'abord enregistré, puis diffusé. Si la diffusion échoue — client déconnecté, courtier
 * saturé —, le message demeure au dossier et sera lu au prochain chargement. L'inverse produirait
 * des messages visibles à l'écran et absents du dossier.
 */
@Component
public class DiffuseurTempsReel {

    /** File individuelle des refus, adressée au seul émetteur. */
    public static final String FILE_DES_REFUS = "/queue/refus";

    private final SimpMessagingTemplate messagerie;

    public DiffuseurTempsReel(SimpMessagingTemplate messagerie) {
        this.messagerie = messagerie;
    }

    /** Diffuse un message à tous les participants du fil d'un usager. */
    public void diffuserUnMessage(String identifiantUsager, Object message) {
        messagerie.convertAndSend(filDesMessages(identifiantUsager), message);
    }

    /** Diffuse un événement d'appel : ouverture, entrée, fin. */
    public void diffuserUnAppel(String identifiantUsager, Object evenement) {
        messagerie.convertAndSend(filDesAppels(identifiantUsager), evenement);
    }

    /** Diffuse une notification applicative — l'équivalent interne d'une poussée. */
    public void notifier(String identifiantUsager, String titre, String detail) {
        Object notification = Map.of("titre", titre, "detail", detail);
        messagerie.convertAndSend(filDesNotifications(identifiantUsager), notification);
    }

    /**
     * Renvoie un refus à son seul auteur.
     *
     * <p>Le motif est transmis tel que le domaine l'a formulé : un refus qui se contenterait de
     * dire « interdit » obligerait l'utilisateur à deviner, et il redemanderait.
     */
    public void refuser(String destinataire, String motif) {
        messagerie.convertAndSendToUser(destinataire, FILE_DES_REFUS,
                Map.of("refus", true, "motif", motif));
    }

    public static String filDesMessages(String identifiantUsager) {
        return "/topic/usagers/" + identifiantUsager + "/messages";
    }

    public static String filDesAppels(String identifiantUsager) {
        return "/topic/usagers/" + identifiantUsager + "/appels";
    }

    public static String filDesNotifications(String identifiantUsager) {
        return "/topic/usagers/" + identifiantUsager + "/notifications";
    }
}
