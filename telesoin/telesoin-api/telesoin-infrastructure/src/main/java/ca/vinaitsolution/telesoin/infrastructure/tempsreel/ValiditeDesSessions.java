package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import jakarta.servlet.http.HttpSession;
import java.time.Instant;

/**
 * La session HTTP qui a ouvert une connexion temps réel est-elle encore en cours ?
 *
 * <p>Deux réponses selon le magasin des sessions (ADR-0049). En mémoire du conteneur, l'objet gardé à
 * la poignée de main est la session même : invalidée, elle refuse toute lecture. Partagée en base, il
 * n'en est qu'une copie — une déconnexion reçue par une autre instance ne la touche pas, et seule une
 * relecture du magasin dit si la session existe encore. Les deux implantations répondent faux à une
 * session close ou expirée, et vrai sinon.
 */
@FunctionalInterface
public interface ValiditeDesSessions {

    boolean enCours(HttpSession session, Instant maintenant);
}
