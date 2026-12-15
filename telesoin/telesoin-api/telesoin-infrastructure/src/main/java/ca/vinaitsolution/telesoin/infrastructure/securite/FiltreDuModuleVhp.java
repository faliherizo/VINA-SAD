package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.application.plateforme.vhp.GardeDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.infrastructure.web.ReponseProbleme;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * Refuse toute requête authentifiée d'un établissement dont la plateforme VHP n'ouvre pas le module SAD (US-639, écart
 * G-3, ADR-0271).
 *
 * <p>Dans la chaîne de sécurité, juste après l'identité, et non dans chaque cas d'utilisation : une adresse ajoutée
 * demain est couverte sans que personne y pense, et toute session déjà ouverte l'est aussi, à la requête qui suit la
 * désactivation.
 *
 * <p>Seule la porte reste ouverte : se connecter, se déconnecter, et ce qu'il faut pour y arriver. Sans cela, une
 * session refusée occuperait le navigateur, et le compte d'exploitation ne pourrait pas s'y connecter à sa place.
 *
 * <p>La session n'est pas fermée, et le refus n'est jamais un 401 : l'application mobile tient un 401 pour une
 * révocation et efface ce qu'elle garde hors ligne. Une panne de VHP détruirait alors des saisies non transmises.
 */
public class FiltreDuModuleVhp extends OncePerRequestFilter {

    private static final RequestMatcher PORTE = new OrRequestMatcher(
            adresse(HttpMethod.POST, "/api/session"),
            adresse(HttpMethod.DELETE, "/api/session"),
            adresse(HttpMethod.POST, "/api/session/second-facteur"),
            adresse(HttpMethod.GET, "/api/session/federation/**"),
            adresse(HttpMethod.GET, "/api/session/identite-numerique/**"),
            adresse(HttpMethod.GET, "/api/interface/libelles/connexion"));

    private final GardeDuModuleVhp garde;
    private final HandlerExceptionResolver refus;

    /** @param refus le gestionnaire d'erreurs de l'API, pour un refus traduit et de même forme que les autres */
    public FiltreDuModuleVhp(GardeDuModuleVhp garde, HandlerExceptionResolver refus) {
        this.garde = garde;
        this.refus = refus;
    }

    private static RequestMatcher adresse(HttpMethod methode, String patron) {
        return PathPatternRequestMatcher.withDefaults().matcher(methode, patron);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requete) {
        return PORTE.matches(requete);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain chaine)
            throws ServletException, IOException {
        Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
        if (authentification != null && authentification.getPrincipal() instanceof UtilisateurTelesoin utilisateur) {
            try {
                garde.exigerOuvert(utilisateur.etablissement(), utilisateur.roles());
            } catch (AccesVhpRefuse ferme) {
                refuser(requete, reponse, ferme);
                return;
            }
        }
        chaine.doFilter(requete, reponse);
    }

    private void refuser(HttpServletRequest requete, HttpServletResponse reponse, AccesVhpRefuse ferme)
            throws IOException {
        if (refus.resolveException(requete, reponse, null, ferme) == null) {
            // Le client n'accepte pas le JSON que le gestionnaire rendrait : le refus s'écrit quand même.
            ReponseProbleme.ecrire(requete, reponse, statut(ferme), "VHP", ferme.getMessage());
        }
    }

    /** 403 : s'adresser à l'administration; 503 : réessayer. */
    public static HttpStatus statut(AccesVhpRefuse ferme) {
        return ferme.estPassager() ? HttpStatus.SERVICE_UNAVAILABLE : HttpStatus.FORBIDDEN;
    }
}
