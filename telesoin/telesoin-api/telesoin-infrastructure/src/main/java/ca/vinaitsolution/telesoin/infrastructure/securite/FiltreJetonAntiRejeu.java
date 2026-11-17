package ca.vinaitsolution.telesoin.infrastructure.securite;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.lang.NonNull;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Force le dépôt du jeton d'anti-rejeu.
 *
 * <p>Depuis Spring Security 6, la résolution du jeton est <strong>différée</strong> : le témoin
 * n'est écrit que si quelque chose le réclame pendant la requête. Or rien ne le réclame — l'API
 * n'affiche aucun formulaire — et le témoin n'était donc jamais déposé.
 *
 * <p>Conséquence, découverte par les essais sur la pile complète : le client Angular, qui renvoie
 * le jeton dans « X-XSRF-TOKEN » lorsqu'il en possède un, n'en possédait aucun. <strong>Toutes les
 * écritures étaient refusées</strong> par un « 403 » impossible à distinguer d'un refus
 * d'habilitation — le pire des symptômes, puisqu'il envoie chercher le défaut à l'autre bout de la
 * chaîne.
 *
 * <p>Lire le jeton suffit à le faire écrire : c'est l'appel à {@code getToken()} qui déclenche
 * l'enregistrement dans le témoin.
 */
public class FiltreJetonAntiRejeu extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest requete,
                                    @NonNull HttpServletResponse reponse,
                                    @NonNull FilterChain chaine) throws ServletException, IOException {
        CsrfToken jeton = (CsrfToken) requete.getAttribute(CsrfToken.class.getName());
        if (jeton != null) {
            // La valeur n'est pas utilisée : c'est sa lecture qui provoque le dépôt du témoin.
            jeton.getToken();
        }
        chaine.doFilter(requete, reponse);
    }
}
