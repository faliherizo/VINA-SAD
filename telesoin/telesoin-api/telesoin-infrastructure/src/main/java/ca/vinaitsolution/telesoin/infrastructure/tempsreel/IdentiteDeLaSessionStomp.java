package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.application.donnees.ComptesEnVigueur;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import java.time.Clock;
import java.util.Set;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * Exige, à chaque trame qui demande quelque chose, une identité authentifiée, une session HTTP en
 * cours et un compte en vigueur.
 *
 * <p>L'identité est établie à la poignée de main ({@link PoigneeDeMainAuthentifiee}), depuis la
 * session HTTP, et devient le principal de la connexion. Les en-têtes {@code X-Telesoin-*} de la trame
 * « CONNECT », qui la portaient jusqu'ici, ne sont plus lus du tout (ADR-0022) : un client les écrit
 * comme il veut, et c'est précisément ce qui permettait de se déclarer n'importe qui.
 *
 * <p><strong>Un compte qui n'est plus en vigueur perd sa voie comme il perd ses requêtes</strong>
 * (FONC-S06, FONC-S07, DYN-SA-02) : compte détruit ou désactivé, établissement suspendu ou en clôture,
 * session HTTP close ou expirée. Une connexion WebSocket dure des heures, bien au-delà de la requête
 * qui l'a ouverte : la poignée de main d'une telle session est refusée par la chaîne HTTP, mais une
 * connexion déjà ouverte continuerait sans cette garde. La connexion, l'abonnement et l'envoi relisent
 * donc le compte, comme chaque requête HTTP le fait — et chaque diffusion aussi
 * ({@link RevalidationDesDiffusions}), par la même méthode. Une identité d'en-têtes de développement
 * ne désigne aucun compte : elle n'est pas relue, comme sur la voie HTTP.
 *
 * <p>La connexion acceptée est inscrite à {@link ConnexionsTempsReel}, où la revalidation des
 * diffusions retrouve l'identité de son destinataire.
 */
@Component
public class IdentiteDeLaSessionStomp implements ChannelInterceptor {

    /** Les trames qui demandent quelque chose; se désabonner ou se déconnecter n'exige rien. */
    private static final Set<StompCommand> DEMANDES =
            Set.of(StompCommand.CONNECT, StompCommand.STOMP, StompCommand.SUBSCRIBE, StompCommand.SEND);

    private static final Set<StompCommand> CONNEXIONS = Set.of(StompCommand.CONNECT, StompCommand.STOMP);

    private final ComptesEnVigueur comptes;
    private final ConnexionsTempsReel connexions;
    private final Clock horloge;
    private final ValiditeDesSessions validite;

    public IdentiteDeLaSessionStomp(ComptesEnVigueur comptes, ConnexionsTempsReel connexions, Clock horloge,
                                    ValiditeDesSessions validite) {
        this.comptes = comptes;
        this.connexions = connexions;
        this.horloge = horloge;
        this.validite = validite;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel canal) {
        StompHeaderAccessor accesseur = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accesseur == null || !DEMANDES.contains(accesseur.getCommand())) {
            return message;
        }
        UtilisateurTempsReel identite = UtilisateurTempsReel.de(accesseur.getUser());
        exigerEnVigueur(identite);
        if (CONNEXIONS.contains(accesseur.getCommand())) {
            connexions.inscrire(accesseur.getSessionId(), identite);
        }
        return message;
    }

    /**
     * Refuse une identité dont la session est close ou expirée, ou dont le compte n'est plus en
     * vigueur.
     *
     * @throws AccesRefuse si cette connexion ne doit plus rien demander ni recevoir
     */
    void exigerEnVigueur(UtilisateurTempsReel identite) {
        if (!identite.issuDUneSession()) {
            return;
        }
        if (!identite.sessionEnCours(horloge.instant(), validite)) {
            throw new AccesRefuse("refus.infrastructure.tempsreel.session-qui-ouvert-connexion-close",
                    "La session qui a ouvert cette connexion est close.");
        }
        if (!comptes.enVigueur(identite.utilisateur().identifiant(), identite.utilisateur().etablissement())) {
            throw new AccesRefuse("refus.infrastructure.tempsreel.compte-session-plus-vigueur",
                    "Le compte de cette session n'est plus en vigueur.");
        }
    }
}
