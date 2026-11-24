package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import ca.vinaitsolution.telesoin.application.clientexterne.ConsignerLesAppelsExternes;
import ca.vinaitsolution.telesoin.application.clientexterne.ConsignerLesAppelsExternes.AppelExterne;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Consigne au journal d'utilisation chaque appel d'un client externe admis (critère 19.2 du Devis, ADR-0096), quelle
 * qu'en soit l'issue : réussi, refusé par un scope ou par le cas d'utilisation, ou hors quota.
 *
 * <p>Placé juste après l'authentification par jeton : un appel non authentifié n'a ni auteur ni établissement, et
 * reste au journal technique. Comme l'aspect de journalisation, il ne fait jamais échouer l'appel qu'il observe.
 */
public final class FiltreDuJournalDesAppelsExternes extends OncePerRequestFilter {

    private static final Logger JOURNAL_TECHNIQUE = LoggerFactory.getLogger(FiltreDuJournalDesAppelsExternes.class);

    private final ConsignerLesAppelsExternes consigner;
    private final Clock horloge;

    public FiltreDuJournalDesAppelsExternes(ConsignerLesAppelsExternes consigner, Clock horloge) {
        this.consigner = consigner;
        this.horloge = horloge;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest requete, HttpServletResponse reponse, FilterChain chaine)
            throws ServletException, IOException {
        if (!(SecurityContextHolder.getContext().getAuthentication() instanceof AuthentificationDuClientExterne client)) {
            chaine.doFilter(requete, reponse);
            return;
        }
        Instant debut = horloge.instant();
        int statut = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
        try {
            chaine.doFilter(requete, reponse);
            statut = reponse.getStatus();
        } finally {
            consignerSansEchouer(client, new AppelExterne(client.client(), requete.getMethod(), requete.getRequestURI(),
                    statut, debut));
        }
    }

    private void consignerSansEchouer(AuthentificationDuClientExterne client, AppelExterne appel) {
        try {
            ContexteAutorisation contexte = client.getPrincipal().versContexteDuDomaine();
            consigner.consigner(contexte, appel);
        } catch (RuntimeException echec) {
            JOURNAL_TECHNIQUE.error("Journalisation de l'appel externe impossible — l'appel lui-même n'est pas affecté.",
                    echec);
        }
    }
}
