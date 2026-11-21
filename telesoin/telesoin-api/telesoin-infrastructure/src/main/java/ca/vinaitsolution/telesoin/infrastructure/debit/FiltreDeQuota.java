package ca.vinaitsolution.telesoin.infrastructure.debit;

import ca.vinaitsolution.telesoin.application.debit.ConsommerUnQuota;
import ca.vinaitsolution.telesoin.domain.debit.Consommation;
import ca.vinaitsolution.telesoin.domain.debit.Quota;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import ca.vinaitsolution.telesoin.infrastructure.web.ReponseProbleme;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Quota de requêtes par client sur l'API (Devis 19.2, ADR-0049).
 *
 * <p>Chaque réponse de {@code /api/**} dit au client où il en est — {@code RateLimit-Limit},
 * {@code RateLimit-Remaining}, {@code RateLimit-Reset} (secondes), selon le projet de norme de
 * l'IETF sur les en-têtes de limitation de débit. Au-delà du quota : 429, {@code Retry-After} et un
 * {@code ProblemDetail}, sans dire quel quota a joué ni pour quel client.
 *
 * <p>Placé après l'authentification, pour compter un client connecté par son compte et non par une
 * adresse que partagent des centaines de postes d'un même établissement. Les sondes de santé, les
 * métriques et la voie temps réel ne sont pas sous quota : un orchestrateur qui reçoit 429 sur une
 * sonde retirerait de la rotation une instance saine.
 */
public class FiltreDeQuota extends OncePerRequestFilter {

    private final ConsommerUnQuota quotas;
    private final ReglesDeQuota regles;

    public FiltreDeQuota(ConsommerUnQuota quotas, ReglesDeQuota regles) {
        this.quotas = quotas;
        this.regles = regles;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest requete) {
        return !requete.getRequestURI().startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain chaine)
            throws ServletException, IOException {
        Authentication authentification = SecurityContextHolder.getContext().getAuthentication();
        Consommation consommation = authentification != null
                && authentification.getPrincipal() instanceof UtilisateurTelesoin utilisateur
                ? consommer("compte:" + utilisateur.etablissement().code() + ":" + utilisateur.identifiant(),
                        regles.parCompte())
                : consommer("adresse:" + requete.getRemoteAddr(), regles.parAdresse());
        long reinitialisation = consommation.secondesAvantReinitialisation();
        reponse.setHeader("RateLimit-Limit", Integer.toString(consommation.limite()));
        reponse.setHeader("RateLimit-Remaining", Long.toString(consommation.restant()));
        reponse.setHeader("RateLimit-Reset", Long.toString(reinitialisation));
        if (consommation.acceptee()) {
            chaine.doFilter(requete, reponse);
            return;
        }
        reponse.setHeader("Retry-After", Long.toString(reinitialisation));
        ReponseProbleme.ecrire(requete, reponse, HttpStatus.TOO_MANY_REQUESTS, "Trop de requêtes",
                "Le quota de requêtes est atteint. Réessayez dans " + reinitialisation + " seconde(s).");
    }

    private Consommation consommer(String client, Quota quota) {
        return quotas.consommer(client, quota);
    }
}
