package ca.vinaitsolution.telesoin.infrastructure.web;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

/**
 * Réponse d'erreur au format {@code ProblemDetail} (RFC 9457) écrite par un filtre, avant tout
 * contrôleur — là où {@link GestionnaireErreurs} ne peut pas intervenir.
 *
 * <p>Même forme que les réponses du gestionnaire : un client n'a qu'un format d'erreur à lire, que le
 * refus vienne d'un filtre ou d'un contrôleur.
 */
public final class ReponseProbleme {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private ReponseProbleme() {
    }

    public static void ecrire(HttpServletRequest requete, HttpServletResponse reponse, HttpStatus statut,
                              String titre, String detail) throws IOException {
        Map<String, Object> probleme = new LinkedHashMap<>();
        probleme.put("type", "about:blank");
        probleme.put("title", titre);
        probleme.put("status", statut.value());
        // Sans détail, le client garde son propre message, traduit : un refus d'accès n'a rien à dire de plus.
        if (detail != null) {
            probleme.put("detail", detail);
        }
        probleme.put("instance", requete.getRequestURI());
        reponse.setStatus(statut.value());
        reponse.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        reponse.setCharacterEncoding(StandardCharsets.UTF_8.name());
        JSON.writeValue(reponse.getOutputStream(), probleme);
    }
}
