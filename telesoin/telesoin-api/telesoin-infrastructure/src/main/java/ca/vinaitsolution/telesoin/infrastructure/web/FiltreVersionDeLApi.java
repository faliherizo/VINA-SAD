package ca.vinaitsolution.telesoin.infrastructure.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Versionnement de l'API par en-tête (Devis 19.2, ADR-0049).
 *
 * <p>Toute réponse de {@code /api/**} porte {@code Api-Version}. Un client peut exiger une version
 * majeure par le même en-tête; sans lui, il reçoit la version en vigueur. Une version que la
 * plateforme ne sert pas est refusée (400) plutôt que servie par une autre : un client qui attend un
 * contrat ne doit pas en recevoir un différent sans le savoir.
 *
 * <p>Par en-tête et non par préfixe d'adresse : les adresses actuelles restent valables telles
 * quelles — l'interface, l'application mobile et les intégrations n'ont rien à changer — et une
 * version majeure future se sert sur les mêmes adresses, côte à côte avec l'ancienne pendant la
 * période de dépréciation annoncée.
 */
public class FiltreVersionDeLApi extends OncePerRequestFilter {

    public static final String ENTETE = "Api-Version";
    public static final String VERSION_EN_VIGUEUR = "1";

    private static final Set<String> VERSIONS_SERVIES = Set.of(VERSION_EN_VIGUEUR);

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requete) {
        return !requete.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain chaine)
            throws ServletException, IOException {
        String demandee = requete.getHeader(ENTETE);
        reponse.setHeader(ENTETE, VERSION_EN_VIGUEUR);
        if (demandee == null || VERSIONS_SERVIES.contains(demandee.strip())) {
            chaine.doFilter(requete, reponse);
            return;
        }
        ReponseProbleme.ecrire(requete, reponse, HttpStatus.BAD_REQUEST, "Version d'API non servie",
                "Cette plateforme sert la version " + VERSION_EN_VIGUEUR + " de son API.");
    }
}
