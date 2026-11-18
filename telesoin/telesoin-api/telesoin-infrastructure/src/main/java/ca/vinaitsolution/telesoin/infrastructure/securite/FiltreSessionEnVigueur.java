package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.application.donnees.ComptesEnVigueur;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Optional;
import org.springframework.lang.NonNull;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Refuse la requête d'une session dont le compte a disparu (FONC-S06, FONC-S07; annexe 10.23.06 A).
 *
 * <p>La session garde côté serveur l'identité déposée à son ouverture ({@link EtablirLaSessionHttp}),
 * et rien ne l'avertissait que le compte venait d'être détruit : l'usager effacé sur instruction, ou
 * le personnel d'un établissement détruit au terme du contrat, continuait d'agir jusqu'à l'expiration
 * de la session. Chaque requête relit donc son compte; s'il n'existe plus, la session est invalidée
 * et la requête reçoit 401, sans atteindre aucun contrôleur.
 *
 * <p>Seule l'identité <em>déposée dans la session</em> est contrôlée : celle des en-têtes de
 * développement ({@link FiltreIdentite}) ne correspond à aucun compte, et ne vit que le temps d'une
 * requête. Lire l'attribut de session plutôt que le contexte courant évite aussi de dépendre de
 * l'ordre dans lequel ces deux filtres s'exécutent.
 *
 * <p>Pas un bean Spring, pour la même raison que {@link FiltreIdentite} : la configuration de
 * sécurité l'instancie, sans quoi le conteneur l'enregistrerait une seconde fois hors de la chaîne.
 */
public class FiltreSessionEnVigueur extends OncePerRequestFilter {

    private final ComptesEnVigueur comptes;

    public FiltreSessionEnVigueur(ComptesEnVigueur comptes) {
        this.comptes = comptes;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest requete, @NonNull HttpServletResponse reponse,
                                    @NonNull FilterChain chaine) throws ServletException, IOException {
        HttpSession session = requete.getSession(false);
        Optional<UtilisateurTelesoin> utilisateur = utilisateurDe(session);
        if (utilisateur.isPresent()
                && !comptes.enVigueur(utilisateur.get().identifiant(), utilisateur.get().etablissement())) {
            session.invalidate();
            SecurityContextHolder.clearContext();
            reponse.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        chaine.doFilter(requete, reponse);
    }

    private static Optional<UtilisateurTelesoin> utilisateurDe(HttpSession session) {
        if (session == null || !(session.getAttribute(HttpSessionSecurityContextRepository.SPRING_SECURITY_CONTEXT_KEY)
                instanceof SecurityContext contexte)) {
            return Optional.empty();
        }
        Authentication authentification = contexte.getAuthentication();
        return authentification != null && authentification.getPrincipal() instanceof UtilisateurTelesoin utilisateur
                ? Optional.of(utilisateur)
                : Optional.empty();
    }
}
