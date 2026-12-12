package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.application.communication.EchangerDesMessages;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import java.util.UUID;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.stereotype.Controller;

/**
 * Point d'entrée STOMP de la messagerie instantanée (section 10.6 de l'avis).
 *
 * <p>Le cycle est celui de l'écriture ordinaire, avec une diffusion en plus : le message est
 * <strong>d'abord enregistré</strong> par le cas d'utilisation — qui applique le consentement, le
 * cloisonnement et la journalisation —, <strong>puis diffusé</strong>. Aucune règle n'est rejouée
 * ici : dupliquer le contrôle d'accès dans le transport le ferait diverger de l'original.
 *
 * <p>Un message refusé ne produit aucune diffusion et revient à son seul auteur, avec le motif
 * formulé par le domaine.
 *
 * <p><strong>L'identité est celle de la session HTTP</strong> qui a ouvert la connexion
 * ({@link PoigneeDeMainAuthentifiee}), jamais celle d'un en-tête ou de la charge utile : un client qui
 * pourrait la déclarer pourrait écrire au nom d'un autre (ADR-0022). Son contexte d'autorisation —
 * permissions résolues et portée d'équipe comprises — est reconstitué par le même
 * {@link FournisseurContexte} que pour une requête HTTP : la décision ne dépend pas du transport.
 */
@Controller
public class MessagerieWebSocketController {

    private final EchangerDesMessages echangerDesMessages;
    private final DiffuseurTempsReel diffuseur;
    private final FournisseurContexte contextes;
    private final AnnoncesDeLaMessagerie annonces;

    public MessagerieWebSocketController(EchangerDesMessages echangerDesMessages,
                                         DiffuseurTempsReel diffuseur, FournisseurContexte contextes,
                                         AnnoncesDeLaMessagerie annonces) {
        this.echangerDesMessages = echangerDesMessages;
        this.diffuseur = diffuseur;
        this.contextes = contextes;
        this.annonces = annonces;
    }

    public record MessageEmis(String contenu) {
    }

    @MessageMapping("/usagers/{identifiantUsager}/messages")
    public void recevoir(@DestinationVariable String identifiantUsager,
                         SimpMessageHeaderAccessor accesseur,
                         @Payload MessageEmis message) {

        ContexteAutorisation contexte =
                contextes.de(UtilisateurTempsReel.de(accesseur.getUser()).utilisateur());
        IdentifiantUsager usager = IdentifiantUsager.de(identifiantUsager);

        try {
            UUID identifiant = echangerDesMessages.envoyer(contexte, usager, message.contenu());
            annonces.messageEnregistre(contexte, usager, identifiant);

        } catch (RuntimeException refus) {
            diffuseur.refuser(contexte.identifiantUtilisateur(), refus.getMessage());
        }
    }

}
