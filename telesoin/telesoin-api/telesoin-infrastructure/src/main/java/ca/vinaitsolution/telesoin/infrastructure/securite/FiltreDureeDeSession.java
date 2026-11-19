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
import org.springframework.lang.NonNull;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Durée de vie d'une session ouverte par connexion (devis 18.7, 18.14; ADR-0025).
 *
 * <p>Deux bornes, fixées par l'établissement au moment de l'ouverture :
 *
 * <ul>
 *   <li>l'<strong>inactivité</strong> — un poste partagé laissé ouvert ne le reste pas pour qui
 *       passe ensuite;</li>
 *   <li>la <strong>revalidation institutionnelle</strong> — une session ouverte par le fournisseur
 *       de l'établissement ne lui survit pas au-delà du délai fixé : elle doit y repasser, et une
 *       identité désactivée dans l'annuaire y est alors refusée, sans intervention de personne.</li>
 * </ul>
 *
 * <p>Les requêtes que l'interface émet d'elle-même (relevé de messagerie, sonde de session)
 * portent {@code X-Telesoin-Arriere-Plan} : elles ne comptent pas comme activité, sans quoi une
 * page ouverte ne serait jamais inactive.
 *
 * <p>Pas un bean Spring, comme {@link FiltreSessionEnVigueur} : la configuration de sécurité
 * l'instancie.
 */
public class FiltreDureeDeSession extends OncePerRequestFilter {

    static final String ARRIERE_PLAN = "X-Telesoin-Arriere-Plan";
    static final String ETABLISSEMENT_A_REVALIDER = "X-Telesoin-Etablissement-Federation";

    private final Clock horloge;

    public FiltreDureeDeSession(Clock horloge) {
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
        Instant maintenant = horloge.instant();
        if (aRevalider(session, maintenant)) {
            String etablissement = EtablirLaSessionHttp.etablissementFederation(session).orElse("");
            fermer(session);
            reponse.setHeader(ETABLISSEMENT_A_REVALIDER, etablissement);
            RefusDeSession.ecrire(reponse, HttpServletResponse.SC_UNAUTHORIZED, "revalidation",
                    "Votre session doit être revalidée auprès du service d'identités de votre établissement.");
            return;
        }
        if (inactive(session, maintenant)) {
            fermer(session);
            RefusDeSession.ecrire(reponse, HttpServletResponse.SC_UNAUTHORIZED, "inactivite",
                    "Votre session a été fermée après une période d'inactivité. Reconnectez-vous.");
            return;
        }
        if (requete.getHeader(ARRIERE_PLAN) == null) {
            session.setAttribute(EtablirLaSessionHttp.DERNIERE_ACTIVITE, maintenant);
        }
        chaine.doFilter(requete, reponse);
    }

    private static boolean aRevalider(HttpSession session, Instant maintenant) {
        return session.getAttribute(EtablirLaSessionHttp.VALABLE_JUSQUA) instanceof Instant echeance
                && !maintenant.isBefore(echeance);
    }

    private static boolean inactive(HttpSession session, Instant maintenant) {
        return session.getAttribute(EtablirLaSessionHttp.DERNIERE_ACTIVITE) instanceof Instant derniere
                && session.getAttribute(EtablirLaSessionHttp.INACTIVITE) instanceof Long secondes
                && !maintenant.isBefore(derniere.plus(Duration.ofSeconds(secondes)));
    }

    private static void fermer(HttpSession session) {
        session.invalidate();
        SecurityContextHolder.clearContext();
    }
}
