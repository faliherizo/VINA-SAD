package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.application.communication.EchangerDesMessages;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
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
 * <p><strong>L'identité vient de la trame de connexion</strong>, capturée une fois par
 * {@link IdentiteDeLaSessionStomp}, et non de la charge utile : un client qui pourrait déclarer son
 * identité à chaque message pourrait écrire au nom d'un autre. Elle cédera la place au jeton
 * OpenID Connect au même moment que le reste.
 */
@Controller
public class MessagerieWebSocketController {

    private final EchangerDesMessages echangerDesMessages;
    private final DiffuseurTempsReel diffuseur;

    public MessagerieWebSocketController(EchangerDesMessages echangerDesMessages,
                                         DiffuseurTempsReel diffuseur) {
        this.echangerDesMessages = echangerDesMessages;
        this.diffuseur = diffuseur;
    }

    public record MessageEmis(String contenu) {
    }

    @MessageMapping("/usagers/{identifiantUsager}/messages")
    public void recevoir(@DestinationVariable String identifiantUsager,
                         SimpMessageHeaderAccessor accesseur,
                         @Payload MessageEmis message) {

        ContexteAutorisation contexte =
                IdentiteDeLaSessionStomp.contexteDe(accesseur.getSessionAttributes());
        IdentifiantUsager usager = IdentifiantUsager.de(identifiantUsager);

        try {
            UUID identifiant = echangerDesMessages.envoyer(contexte, usager, message.contenu());

            // Le fil est relu depuis le dépôt plutôt que reconstruit ici : la vue diffusée est
            // exactement celle que rendra le prochain chargement de page, ce qui évite qu'un
            // message apparaisse différemment selon qu'il est arrivé en direct ou au rechargement.
            echangerDesMessages.fil(contexte, usager, Pagination.premiere()).elements().stream()
                    .filter(vue -> vue.identifiant().equals(identifiant.toString()))
                    .findFirst()
                    .ifPresent(vue -> diffuseur.diffuserUnMessage(identifiantUsager, vue));

        } catch (RuntimeException refus) {
            diffuseur.refuser(contexte.identifiantUtilisateur(), refus.getMessage());
        }
    }

}
