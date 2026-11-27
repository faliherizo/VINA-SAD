package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.web.firewall.RequestRejectedException;

@DisplayName("Refus du pare-feu applicatif : 400 en problem+json avec les en-têtes de sécurité (TI-HDR-01, ADR-0145)")
class RefusDuPareFeuApplicatifTest {

    @Test
    @DisplayName("une adresse rejetée part en 400, nosniff, DENY, no-store, sans nommer la règle qui a joué")
    void refus() throws Exception {
        MockHttpServletResponse reponse = new MockHttpServletResponse();

        new RefusDuPareFeuApplicatif().handle(new MockHttpServletRequest("GET", "/api/x/%2e%2e%2fetc"), reponse,
                new RequestRejectedException("The request was rejected because the URL contained an encoded '%2F'"));

        assertThat(reponse.getStatus()).isEqualTo(400);
        assertThat(reponse.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(reponse.getHeader("X-Frame-Options")).isEqualTo("DENY");
        assertThat(reponse.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(reponse.getContentType()).startsWith("application/problem+json");
        assertThat(reponse.getContentAsString()).contains("\"status\":400").doesNotContain("%2F")
                .doesNotContain("rejected");
    }
}
