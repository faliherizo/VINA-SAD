package ca.vinaitsolution.telesoin.infrastructure.tempsreel;

import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import jakarta.servlet.http.HttpSession;
import java.security.Principal;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.socket.server.support.DefaultHandshakeHandler;

/**
 * Établit l'identité de la voie temps réel à la poignée de main, depuis la requête HTTP authentifiée.
 *
 * <p><strong>Historique (ADR-0022).</strong> L'identité se lisait jusqu'ici dans les en-têtes
 * {@code X-Telesoin-*} de la trame STOMP « CONNECT », que le client écrit comme il veut : n'importe
 * quel client pouvait se déclarer n'importe quel utilisateur, de n'importe quel établissement, avec
 * n'importe quels rôles, puis écouter et écrire sur les fils d'autrui. La poignée de main, elle, est
 * une requête HTTP ordinaire, à laquelle le navigateur joint de lui-même le témoin de session : la
 * chaîne de sécurité l'a déjà authentifiée quand elle arrive ici. C'est cette identité, et elle seule,
 * qui devient celle de la connexion; la trame « CONNECT » n'est plus lue.
 *
 * <p>Deux provenances, comme pour toute requête HTTP :
 *
 * <ul>
 *   <li>la <strong>session</strong> — la seule en production. Elle l'emporte toujours, y compris en
 *       développement, et le compte qu'elle désigne sera relu à chaque trame
 *       ({@link IdentiteDeLaSessionStomp});</li>
 *   <li>les <strong>en-têtes de développement</strong> de la requête de poignée de main, quand le
 *       filtre d'identité les admet (profil de développement, sans session ouverte) — exactement la
 *       règle de {@code FiltreIdentite}, qui les a déjà lus. Une telle identité ne correspond à aucun
 *       compte, et n'est donc pas relue.</li>
 * </ul>
 *
 * <p>Une poignée de main sans l'une ni l'autre est refusée — elle l'est déjà par la chaîne de
 * sécurité, ce refus-ci est la seconde barrière : la voie ne s'ouvre jamais sans identité.
 *
 * <p>La classe est à la fois intercepteur (qui refuse ou range l'identité) et gestionnaire de poignée
 * de main (qui en fait le <em>principal</em> de la connexion) : les deux gestes lisent la même valeur,
 * et les séparer obligerait à partager une clé d'attribut entre deux classes.
 */
@Component
public class PoigneeDeMainAuthentifiee extends DefaultHandshakeHandler implements HandshakeInterceptor {

    static final String ATTRIBUT_IDENTITE = PoigneeDeMainAuthentifiee.class.getName() + ".identite";

    @Override
    public boolean beforeHandshake(@NonNull ServerHttpRequest requete, @NonNull ServerHttpResponse reponse,
                                   @NonNull WebSocketHandler gestionnaire, @NonNull Map<String, Object> attributs) {
        Optional<UtilisateurTempsReel> identite = identiteDe(requete);
        if (identite.isEmpty()) {
            reponse.setStatusCode(HttpStatus.UNAUTHORIZED);
            return false;
        }
        attributs.put(ATTRIBUT_IDENTITE, identite.get());
        return true;
    }

    @Override
    public void afterHandshake(@NonNull ServerHttpRequest requete, @NonNull ServerHttpResponse reponse,
                               @NonNull WebSocketHandler gestionnaire, Exception erreur) {
        // Rien à faire après coup : l'identité est rangée avant l'ouverture, ou la voie est refusée.
    }

    /** Le principal de la connexion est l'identité établie avant l'ouverture, jamais une autre. */
    @Override
    protected Principal determineUser(@NonNull ServerHttpRequest requete, @NonNull WebSocketHandler gestionnaire,
                                      @NonNull Map<String, Object> attributs) {
        return (Principal) attributs.get(ATTRIBUT_IDENTITE);
    }

    private static Optional<UtilisateurTempsReel> identiteDe(ServerHttpRequest requete) {
        if (!(requete instanceof ServletServerHttpRequest servlet)) {
            return Optional.empty();
        }
        HttpSession session = servlet.getServletRequest().getSession(false);
        Optional<UtilisateurTelesoin> deLaSession = EtablirLaSessionHttp.identiteOuverteParConnexion(session);
        if (deLaSession.isPresent()) {
            return deLaSession.map(utilisateur -> UtilisateurTempsReel.deLaSession(utilisateur, session));
        }
        return requete.getPrincipal() instanceof Authentication authentification
                && authentification.getPrincipal() instanceof UtilisateurTelesoin deDeveloppement
                ? Optional.of(UtilisateurTempsReel.deDeveloppement(deDeveloppement))
                : Optional.empty();
    }
}
