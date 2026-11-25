package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import ca.vinaitsolution.telesoin.infrastructure.web.ReponseProbleme;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;

/**
 * Refus de l'API d'échange externe, rédigés (RFC 6750 § 3, RFC 9457) : 401 sans jeton ou pour un jeton refusé, 403
 * pour un scope manquant. Le corps et l'en-tête {@code WWW-Authenticate} disent quoi corriger — présenter un jeton,
 * en obtenir un autre, demander le scope — sans jamais dire lequel des contrôles a échoué ni pour quel client.
 */
public final class RefusDeLApiExterne implements AuthenticationEntryPoint, AccessDeniedHandler {

    private static final String DOMAINE = "Bearer realm=\"telesoin-api-externe\"";

    @Override
    public void commence(HttpServletRequest requete, HttpServletResponse reponse, AuthenticationException refus)
            throws IOException {
        if (refus instanceof InvalidBearerTokenException) {
            reponse.setHeader(HttpHeaders.WWW_AUTHENTICATE, DOMAINE + ", error=\"invalid_token\"");
            ReponseProbleme.ecrire(requete, reponse, HttpStatus.UNAUTHORIZED, "Jeton refusé",
                    "Le jeton d'accès est invalide, expiré, d'une autre audience, ou son client n'est pas admis. "
                            + "Obtenez un nouveau jeton auprès de l'émetteur.");
            return;
        }
        reponse.setHeader(HttpHeaders.WWW_AUTHENTICATE, DOMAINE);
        ReponseProbleme.ecrire(requete, reponse, HttpStatus.UNAUTHORIZED, "Authentification requise",
                "Présentez un jeton d'accès OAuth2 dans l'en-tête Authorization (Bearer).");
    }

    @Override
    public void handle(HttpServletRequest requete, HttpServletResponse reponse, AccessDeniedException refus)
            throws IOException {
        reponse.setHeader(HttpHeaders.WWW_AUTHENTICATE, DOMAINE + ", error=\"insufficient_scope\"");
        ReponseProbleme.ecrire(requete, reponse, HttpStatus.FORBIDDEN, "Scope insuffisant",
                "Le jeton ne porte pas, ou l'établissement n'a pas accordé, le scope qu'exige cette adresse.");
    }
}
