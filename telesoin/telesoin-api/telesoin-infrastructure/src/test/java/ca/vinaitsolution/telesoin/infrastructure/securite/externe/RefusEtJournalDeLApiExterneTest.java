package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.clientexterne.ConsignerLesAppelsExternes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import jakarta.servlet.ServletException;
import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

@DisplayName("Refus rédigés et journal des appels de l'API d'échange externe (ADR-0096)")
class RefusEtJournalDeLApiExterneTest {

    private static final Instant MIDI = Instant.parse("2026-11-24T17:00:00Z");

    @AfterEach
    void nettoyer() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("401 sans jeton ou pour un jeton refusé, 403 pour un scope manquant : WWW-Authenticate et ProblemDetail")
    void refus() throws IOException {
        RefusDeLApiExterne refus = new RefusDeLApiExterne();
        MockHttpServletRequest requete = new MockHttpServletRequest("GET", "/api/externe/v1/portail");
        requete.setRequestURI("/api/externe/v1/portail");

        MockHttpServletResponse sansJeton = new MockHttpServletResponse();
        refus.commence(requete, sansJeton, new AuthenticationCredentialsNotFoundException("absent"));
        assertThat(sansJeton.getStatus()).isEqualTo(401);
        assertThat(sansJeton.getHeader("WWW-Authenticate")).isEqualTo("Bearer realm=\"telesoin-api-externe\"");
        assertThat(sansJeton.getContentAsString()).contains("Authentification requise").contains("Bearer");

        MockHttpServletResponse invalide = new MockHttpServletResponse();
        refus.commence(requete, invalide, new InvalidBearerTokenException("Client externe révoqué : alpha"));
        assertThat(invalide.getStatus()).isEqualTo(401);
        assertThat(invalide.getHeader("WWW-Authenticate")).contains("error=\"invalid_token\"");
        assertThat(invalide.getContentAsString()).contains("Jeton refusé").doesNotContain("révoqué")
                .doesNotContain("alpha");

        MockHttpServletResponse interdit = new MockHttpServletResponse();
        refus.handle(requete, interdit, new AccessDeniedException("scope"));
        assertThat(interdit.getStatus()).isEqualTo(403);
        assertThat(interdit.getHeader("WWW-Authenticate")).contains("error=\"insufficient_scope\"");
        assertThat(interdit.getContentType()).startsWith("application/problem+json");
    }

    private static final class Journal {
        final List<EntreeJournal> entrees = new ArrayList<>();
        final DepotJournal depot = Mockito.mock(DepotJournal.class);

        Journal() {
            Mockito.doAnswer(appel -> entrees.add(appel.getArgument(0))).when(depot).consigner(Mockito.any());
        }
    }

    private static void authentifier() {
        SecurityContextHolder.getContext().setAuthentication(new AuthentificationDuClientExterne(
                new UtilisateurTelesoin("svc.alpha", IdentifiantEtablissement.capitaleNationale(),
                        EnumSet.of(Role.ROLE_TS_INTERVENANT), "Service alpha"), "partenaire-alpha",
                List.of(new SimpleGrantedAuthority("SCOPE_telesoin.demandes.lire"))));
    }

    @Test
    @DisplayName("consigne l'appel admis avec son statut, ignore l'appel non authentifié, ne fait jamais échouer l'appel")
    void journal() throws ServletException, IOException {
        Journal journal = new Journal();
        FiltreDuJournalDesAppelsExternes filtre = new FiltreDuJournalDesAppelsExternes(
                new ConsignerLesAppelsExternes(journal.depot, Clock.fixed(MIDI, ZoneOffset.UTC)),
                Clock.fixed(MIDI, ZoneOffset.UTC));
        MockHttpServletRequest requete = new MockHttpServletRequest("POST", "/api/externe/v1/mandats/m1/messages");
        requete.setRequestURI("/api/externe/v1/mandats/m1/messages");

        filtre.doFilter(requete, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(journal.entrees).as("sans authentification, ni auteur ni établissement").isEmpty();

        authentifier();
        MockHttpServletResponse reponse = new MockHttpServletResponse();
        filtre.doFilter(requete, reponse, (req, rep) -> ((MockHttpServletResponse) rep).setStatus(403));
        assertThat(journal.entrees).singleElement().satisfies(entree -> {
            assertThat(entree.acte()).isEqualTo(ActeJournalise.APPELER_L_API_EXTERNE);
            assertThat(entree.auteur()).isEqualTo("svc.alpha");
            assertThat(entree.reussi()).isFalse();
            assertThat(entree.precision()).isEqualTo(
                    "client partenaire-alpha : POST /api/externe/v1/mandats/m1/messages → 403");
        });

        assertThatThrownBy(() -> filtre.doFilter(requete, new MockHttpServletResponse(), (req, rep) -> {
            throw new IllegalStateException("panne");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(journal.entrees).hasSize(2).last().satisfies(entree ->
                assertThat(entree.precision()).endsWith("→ 500"));

        Mockito.doThrow(new IllegalStateException("journal saturé")).when(journal.depot).consigner(Mockito.any());
        MockHttpServletResponse servie = new MockHttpServletResponse();
        filtre.doFilter(requete, servie, new MockFilterChain());
        assertThat(servie.getStatus()).as("l'appel est servi malgré le journal en défaut").isEqualTo(200);
    }

    @Test
    @DisplayName("une authentification de session n'est pas un appel externe")
    void autreAuthentification() throws ServletException, IOException {
        Journal journal = new Journal();
        FiltreDuJournalDesAppelsExternes filtre = new FiltreDuJournalDesAppelsExternes(
                new ConsignerLesAppelsExternes(journal.depot, Clock.systemUTC()), Clock.systemUTC());
        SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                "inf.a", "", List.of()));

        filtre.doFilter(new MockHttpServletRequest(), new MockHttpServletResponse(), new MockFilterChain());

        assertThat(journal.entrees).isEmpty();
    }
}
