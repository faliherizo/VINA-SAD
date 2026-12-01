package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.application.communication.SuivreUnDossierEnDirect;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

/**
 * Refus par défaut des destinations : on ne s'abonne qu'à ce qui nous concerne, on n'écrit qu'à
 * l'application.
 *
 * <p>Deux portes restaient ouvertes une fois l'identité établie (ADR-0022) :
 *
 * <ul>
 *   <li>l'<strong>abonnement</strong> à un sujet se faisait par simple nom :
 *       {@code /topic/usagers/{id}/messages} diffusait le fil de n'importe quel usager à quiconque
 *       en connaissait l'identifiant. Il se décide désormais comme la lecture de ce fil par HTTP, et
 *       se borne à l'établissement de la session ({@link SuivreUnDossierEnDirect});</li>
 *   <li>l'<strong>envoi</strong> direct à un sujet de diffusion contournait l'application : le
 *       courtier relaie à tous les abonnés ce qu'on lui adresse, sans enregistrement, sans
 *       consentement — un faux message de l'équipe soignante aurait paru sur le fil d'un usager.
 *       Seules les destinations {@code /app/**}, traitées par les contrôleurs, sont admises.</li>
 * </ul>
 *
 * <p>Les files individuelles ({@code /user/**}) sont admises sans autre examen : le courtier les
 * résout vers la session même qui s'abonne, quel que soit le nom écrit après le préfixe. Leur forme
 * résolue ({@code /queue/...-user<session>}), elle, est refusée comme toute destination non déclarée.
 */
@Component
public class AutorisationDesDestinations implements ChannelInterceptor {

    private static final Pattern DOSSIER_D_UN_USAGER =
            Pattern.compile("^/topic/usagers/([^/]+)/(messages|appels|notifications)$");

    private static final String PREFIXE_INDIVIDUEL = ConfigurationTempsReel.PREFIXE_INDIVIDUEL + "/";
    private static final String PREFIXE_APPLICATION = ConfigurationTempsReel.PREFIXE_APPLICATION + "/";

    private final FournisseurContexte contextes;
    private final SuivreUnDossierEnDirect suivre;

    public AutorisationDesDestinations(FournisseurContexte contextes, SuivreUnDossierEnDirect suivre) {
        this.contextes = contextes;
        this.suivre = suivre;
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel canal) {
        StompHeaderAccessor accesseur = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accesseur == null) {
            return message;
        }
        String destination = accesseur.getDestination() == null ? "" : accesseur.getDestination();
        if (StompCommand.SUBSCRIBE.equals(accesseur.getCommand())) {
            exigerLaLecture(UtilisateurTempsReel.de(accesseur.getUser()), destination);
        } else if (StompCommand.SEND.equals(accesseur.getCommand()) && !destination.startsWith(PREFIXE_APPLICATION)) {
            throw new AccesRefuse("refus.infrastructure.tempsreel.envoi-refuse-seules-destinations-application-admises",
                    "Envoi refusé : seules les destinations de l'application sont admises.");
        }
        return message;
    }

    /**
     * Refuse la lecture d'une destination — à l'abonnement, puis à chaque diffusion
     * ({@link RevalidationDesDiffusions}) : un droit accordé une fois ne vaut pas pour la suite.
     *
     * @param destination la destination telle que le client l'a demandée (forme {@code /user/...}
     *                    pour une file individuelle)
     */
    void exigerLaLecture(UtilisateurTempsReel identite, String destination) {
        if (destination.startsWith(PREFIXE_INDIVIDUEL)) {
            return;
        }
        Matcher dossier = DOSSIER_D_UN_USAGER.matcher(destination);
        if (!dossier.matches()) {
            throw new AccesRefuse("refus.infrastructure.tempsreel.abonnement-refuse-destination-inconnue",
                    "Abonnement refusé : destination inconnue.");
        }
        suivre.exigerLAbonnement(contextes.de(identite.utilisateur()), IdentifiantUsager.de(dossier.group(1)));
    }
}
