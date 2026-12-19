package ca.vinaitsolution.telesoin.infrastructure.debit;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.debit.ConsommerUnQuota;
import ca.vinaitsolution.telesoin.domain.debit.Quota;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.journal.EmpreinteSha256;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Quota de requêtes par client (Devis 19.2, ADR-0049) : les en-têtes que le client lit, le refus
 * qu'il reçoit au-delà, et la façon dont il est reconnu.
 */
@DisplayName("Filtre de quota de l'API")
class FiltreDeQuotaTest {

    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-11-20T10:15:42Z"), ZoneOffset.UTC);
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private final ConsommerUnQuota quotas =
            new ConsommerUnQuota(new CompteurParFenetreEnMemoire(), new EmpreinteSha256(), HORLOGE);
    private final FiltreDeQuota filtre = new FiltreDeQuota(quotas,
            new ReglesDeQuota(new Quota(3, Duration.ofMinutes(1)), new Quota(2, Duration.ofMinutes(1))));

    @AfterEach
    void oublierLIdentite() {
        SecurityContextHolder.clearContext();
    }

    private static MockHttpServletRequest requete(String adresse, String ip) {
        MockHttpServletRequest requete = new MockHttpServletRequest("GET", adresse);
        requete.setRemoteAddr(ip);
        return requete;
    }

    private MockHttpServletResponse passer(MockHttpServletRequest requete) throws Exception {
        MockHttpServletResponse reponse = new MockHttpServletResponse();
        filtre.doFilter(requete, reponse, new MockFilterChain());
        return reponse;
    }

    private static void connecter(String identifiant, String etablissement) {
        UtilisateurTelesoin utilisateur = new UtilisateurTelesoin(identifiant, new IdentifiantEtablissement(etablissement),
                Set.of(Role.ROLE_TS_INTERVENANT));
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(utilisateur, null, utilisateur.autorites()));
    }

    @Test
    @DisplayName("chaque réponse dit la limite, le reste et la réinitialisation en secondes")
    void entetes() throws Exception {
        MockHttpServletResponse reponse = passer(requete("/api/navigation", "10.0.0.1"));

        assertThat(reponse.getStatus()).isEqualTo(200);
        assertThat(reponse.getHeader("RateLimit-Limit")).isEqualTo("2");
        assertThat(reponse.getHeader("RateLimit-Remaining")).isEqualTo("1");
        assertThat(reponse.getHeader("RateLimit-Reset")).isEqualTo("18");
        assertThat(reponse.getHeader("Retry-After")).isNull();
    }

    @Test
    @DisplayName("au-delà du quota : 429, Retry-After et un ProblemDetail qui ne nomme pas le client")
    void refus() throws Exception {
        passer(requete("/api/navigation", "10.0.0.2"));
        passer(requete("/api/navigation", "10.0.0.2"));

        MockHttpServletResponse refusee = passer(requete("/api/navigation", "10.0.0.2"));

        assertThat(refusee.getStatus()).isEqualTo(429);
        assertThat(refusee.getHeader("Retry-After")).isEqualTo("18");
        assertThat(refusee.getHeader("RateLimit-Remaining")).isEqualTo("0");
        assertThat(refusee.getContentType()).startsWith("application/problem+json");
        JsonNode probleme = JSON.readTree(refusee.getContentAsString());
        assertThat(probleme.get("status").asInt()).isEqualTo(429);
        assertThat(probleme.get("title").asString()).isEqualTo("Trop de requêtes");
        assertThat(probleme.get("instance").asString()).isEqualTo("/api/navigation");
        assertThat(refusee.getContentAsString()).doesNotContain("10.0.0.2");
    }

    @Test
    @DisplayName("un client anonyme est compté par son adresse : une autre adresse a son propre quota")
    void parAdresse() throws Exception {
        passer(requete("/api/session", "10.0.0.3"));
        passer(requete("/api/session", "10.0.0.3"));

        assertThat(passer(requete("/api/session", "10.0.0.3")).getStatus()).isEqualTo(429);
        assertThat(passer(requete("/api/session", "10.0.0.4")).getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("un client connecté est compté par son compte, quelle que soit son adresse, avec le quota des comptes")
    void parCompte() throws Exception {
        connecter("inf.tremblay", "SQ-CN");
        assertThat(passer(requete("/api/alertes", "10.0.0.5")).getHeader("RateLimit-Limit")).isEqualTo("3");
        passer(requete("/api/alertes", "10.0.0.6"));
        passer(requete("/api/alertes", "10.0.0.7"));

        assertThat(passer(requete("/api/alertes", "10.0.0.8")).getStatus()).isEqualTo(429);

        connecter("inf.tremblay", "SQ-AT");
        assertThat(passer(requete("/api/alertes", "10.0.0.8")).getStatus())
                .as("le même identifiant dans un autre établissement est un autre client").isEqualTo(200);
    }

    @Test
    @DisplayName("une authentification qui n'est pas une identité de la plateforme est comptée par adresse")
    void autreAuthentification() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("supervision", null));

        assertThat(passer(requete("/api/navigation", "10.0.0.9")).getHeader("RateLimit-Limit")).isEqualTo("2");
    }

    @Test
    @DisplayName("les sondes, les métriques et la voie temps réel ne sont pas sous quota")
    void horsDeLApi() throws Exception {
        for (String adresse : new String[] {"/actuator/health/readiness", "/actuator/prometheus", "/ws/telesoin"}) {
            for (int i = 0; i < 5; i++) {
                MockHttpServletResponse reponse = passer(requete(adresse, "10.0.0.10"));
                assertThat(reponse.getStatus()).isEqualTo(200);
                assertThat(reponse.getHeader("RateLimit-Limit")).isNull();
            }
        }
    }
}
