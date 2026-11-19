package ca.vinaitsolution.telesoin.infrastructure.securite;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

/**
 * Réponse d'un filtre d'encadrement de session : un statut, un code stable que l'interface lit
 * pour savoir quoi faire, et un détail rédigé pour la personne.
 *
 * <p>Le code voyage dans un en-tête et dans le corps : l'en-tête se lit sans analyser le corps, le
 * corps suit la forme {@code application/problem+json} du reste de l'application.
 */
final class RefusDeSession {

    static final String ENTETE = "X-Telesoin-Session";

    private RefusDeSession() {
    }

    static void ecrire(HttpServletResponse reponse, int statut, String code, String detail) throws IOException {
        reponse.setStatus(statut);
        reponse.setHeader(ENTETE, code);
        reponse.setContentType("application/problem+json;charset=UTF-8");
        reponse.getWriter().write("{\"status\":%d,\"code\":\"%s\",\"detail\":\"%s\"}"
                .formatted(statut, code, detail.replace("\"", "'")));
    }
}
