package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import java.security.Principal;
import java.util.Optional;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;

/**
 * Ce qu'une trame de connexion ou de déconnexion dit de la connexion temps réel : sa session STOMP et la
 * personne qui la tient.
 *
 * <p>Le <em>principal</em> est établi par l'intercepteur de la trame CONNECT; il est le seul endroit où
 * l'identité soit disponible à la déconnexion, où plus aucun en-tête ne voyage.
 */
record ConnexionTempsReel(String session, String utilisateur) {

    /** La personne qui tient la connexion, si la trame en porte une. */
    static Optional<String> utilisateurDe(Message<?> message) {
        return Optional.ofNullable(StompHeaderAccessor.wrap(message).getUser())
                .map(Principal::getName)
                .filter(nom -> !nom.isBlank());
    }

    /** La connexion entière — session et personne —, si la trame porte les deux. */
    static Optional<ConnexionTempsReel> de(Message<?> message) {
        String session = StompHeaderAccessor.wrap(message).getSessionId();
        if (session == null || session.isBlank()) {
            return Optional.empty();
        }
        return utilisateurDe(message).map(utilisateur -> new ConnexionTempsReel(session, utilisateur));
    }
}
