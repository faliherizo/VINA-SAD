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

    /**
     * Ce qu'une session limitée à l'enrôlement peut encore atteindre. La langue du profil et les libellés de
     * l'interface en font partie (critère 1.2, ADR-0123) : l'enrôlement s'affiche dans la langue de la personne,
     * non dans celle du navigateur; ni l'une ni les autres ne disent rien de plus que ce que la session sait déjà.
     */
    private static final List<String> PERMIS_PENDANT_L_ENROLEMENT = List.of("/api/session", "/api/session/**",
            "/api/second-facteur", "/api/second-facteur/**", "/api/mon-compte", "/api/mon-compte/langue",
            "/api/interface/libelles", "/api/navigation", "/api/navigation/modules");

    private static final AntPathMatcher CORRESPONDANCE = new AntPathMatcher();

    /** La preuve d'identité qu'un acte de signature a déjà consommée (ADR-0041). */
    static final String PREUVE_CONSOMMEE_A = "telesoin.session.preuve-consommee-a";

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
        if (ActionsSensibles.estUnActeDeSignature(requete) && !consommer(session)) {
            RefusDeSession.ecrire(reponse, HttpServletResponse.SC_FORBIDDEN, "reauthentification-exigee",
                    "Chaque signature exige de confirmer votre identité.");
            return;
        }
        chaine.doFilter(requete, reponse);
    }

    /**
     * Une preuve d'identité ne sert qu'à un acte de signature (ADR-0041) : on la marque consommée avant
     * l'acte, qu'il aboutisse ou non — un acte refusé se retente après une nouvelle preuve.
     */
    private static boolean consommer(HttpSession session) {
        Object preuve = session.getAttribute(EtablirLaSessionHttp.AUTHENTIFIEE_A);
        if (preuve.equals(session.getAttribute(PREUVE_CONSOMMEE_A))) {
            return false;
        }
        session.setAttribute(PREUVE_CONSOMMEE_A, preuve);
        return true;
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
