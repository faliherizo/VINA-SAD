package ca.vinaitsolution.telesoin.infrastructure.securite;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.firewall.RequestRejectedException;
import org.springframework.security.web.firewall.RequestRejectedHandler;
import org.springframework.stereotype.Component;

/**
 * Refus d'une adresse que le pare-feu applicatif de Spring Security juge dangereuse (pour cent, barre oblique ou point
 * encodés, octet nul, retour de ligne…).
 *
 * <p>Ce refus survient avant la chaîne des filtres : par défaut, il partait en page d'erreur du conteneur, sans aucun
 * des en-têtes de sécurité — le balayage d'intrusion en a relevé deux mille sur les charges de traversée et d'union
 * (TI-HDR-01, ADR-0145). Il part désormais en {@code application/problem+json}, avec ces en-têtes, et sans rien dire
 * de la règle qui a joué.
 */
@Component
public class RefusDuPareFeuApplicatif implements RequestRejectedHandler {

    @Override
    public void handle(HttpServletRequest requete, HttpServletResponse reponse, RequestRejectedException refus)
            throws IOException {
        reponse.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        reponse.setHeader("X-Content-Type-Options", "nosniff");
        reponse.setHeader("X-Frame-Options", "DENY");
        reponse.setHeader("Cache-Control", "no-store");
        reponse.setContentType("application/problem+json;charset=UTF-8");
        reponse.getWriter().write("{\"status\":400,\"title\":\"Requête invalide\",\"detail\":\"La requête est invalide.\"}");
    }
}
