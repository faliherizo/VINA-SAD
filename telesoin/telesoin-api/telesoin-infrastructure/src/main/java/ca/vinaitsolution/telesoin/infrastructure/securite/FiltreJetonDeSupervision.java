package ca.vinaitsolution.telesoin.infrastructure.securite;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Authentifie le collecteur de métriques par un jeton porteur (Devis 13.8, 14.4; ADR-0049).
 *
 * <p>Un collecteur Prometheus ne tient pas de session : il présente à chaque passage le jeton que
 * l'exploitation lui a remis, tiré de l'environnement ({@code TELESOIN_SUPERVISION_JETON}), jamais
 * du dépôt. Sans jeton configuré, rien n'authentifie : l'adresse des métriques reste fermée plutôt
 * qu'ouverte par oubli. La comparaison est à temps constant, pour ne rien laisser deviner du jeton
 * par la durée du refus.
 */
public class FiltreJetonDeSupervision extends OncePerRequestFilter {

    public static final String AUTORITE = "SUPERVISION";

    private static final String PORTEUR = "Bearer ";

    private final byte[] attendu;

    public FiltreJetonDeSupervision(String jeton) {
        this.attendu = jeton == null || jeton.isBlank() ? null : (PORTEUR + jeton.strip()).getBytes(StandardCharsets.UTF_8);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain chaine)
            throws ServletException, IOException {
        String presente = requete.getHeader(HttpHeaders.AUTHORIZATION);
        if (attendu != null && presente != null
                && MessageDigest.isEqual(attendu, presente.getBytes(StandardCharsets.UTF_8))) {
            SecurityContext contexte = SecurityContextHolder.createEmptyContext();
            contexte.setAuthentication(UsernamePasswordAuthenticationToken.authenticated("supervision", null,
                    List.of(new SimpleGrantedAuthority(AUTORITE))));
            SecurityContextHolder.setContext(contexte);
        }
        chaine.doFilter(requete, reponse);
    }
}
