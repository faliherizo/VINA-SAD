package ca.vinaitsolution.telesoin.infrastructure.securite;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.springframework.lang.NonNull;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Contrôles renforcés d'une session ouverte par connexion (devis 18.5, 18.9; ADR-0025).
 *
 * <ul>
 *   <li><strong>Second facteur imposé, non encore enrôlé</strong> : la session ne sert qu'à
 *       l'enrôler. Ouvrir la session puis laisser le compte travailler « en attendant » ferait du
 *       facteur imposé une recommandation.</li>
 *   <li><strong>Action sensible</strong> ({@link ActionsSensibles}) : la dernière preuve d'identité
 *       doit dater de moins que la fenêtre fixée par l'établissement; sinon, la réauthentification
 *       est exigée, et l'interface la demande avant de rejouer l'action.</li>
 * </ul>
 *
 * <p>Seule l'identité déposée par une connexion est contrôlée : celle des en-têtes de
 * développement ne correspond à aucun compte. Pas un bean Spring, comme les autres filtres de la
 * chaîne.
 */
public class FiltreProtectionDesActions extends OncePerRequestFilter {

    /** Ce qu'une session limitée à l'enrôlement peut encore atteindre. */
    private static final List<String> PERMIS_PENDANT_L_ENROLEMENT = List.of("/api/session", "/api/session/**",
            "/api/second-facteur", "/api/second-facteur/**", "/api/mon-compte", "/api/navigation",
            "/api/navigation/modules");

    private static final AntPathMatcher CORRESPONDANCE = new AntPathMatcher();

    private final Clock horloge;

    public FiltreProtectionDesActions(Clock horloge) {
        this.horloge = horloge;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest requete, @NonNull HttpServletResponse reponse,
                                    @NonNull FilterChain chaine) throws ServletException, IOException {
        HttpSession session = requete.getSession(false);
        if (session == null || EtablirLaSessionHttp.identiteOuverteParConnexion(session).isEmpty()) {
            chaine.doFilter(requete, reponse);
            return;
        }
        if (EtablirLaSessionHttp.secondFacteurAEnroler(session) && !permisPendantLEnrolement(requete)) {
            RefusDeSession.ecrire(reponse, HttpServletResponse.SC_FORBIDDEN, "second-facteur-a-enroler",
                    "Votre compte doit d'abord activer son second facteur d'authentification.");
            return;
        }
        if (ActionsSensibles.concerne(requete) && !preuveRecente(session)) {
            RefusDeSession.ecrire(reponse, HttpServletResponse.SC_FORBIDDEN, "reauthentification-exigee",
                    "Cette action exige de confirmer votre identité.");
            return;
        }
        chaine.doFilter(requete, reponse);
    }

    private boolean preuveRecente(HttpSession session) {
        return session.getAttribute(EtablirLaSessionHttp.AUTHENTIFIEE_A) instanceof Instant authentifieeA
                && session.getAttribute(EtablirLaSessionHttp.FENETRE_DE_REAUTHENTIFICATION) instanceof Long secondes
                && horloge.instant().isBefore(authentifieeA.plus(Duration.ofSeconds(secondes)));
    }

    private static boolean permisPendantLEnrolement(HttpServletRequest requete) {
        String chemin = requete.getRequestURI().substring(requete.getContextPath().length());
        return PERMIS_PENDANT_L_ENROLEMENT.stream().anyMatch(motif -> CORRESPONDANCE.match(motif, chemin));
    }
}
