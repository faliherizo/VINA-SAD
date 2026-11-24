package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

@DisplayName("Devis 4.8 — un fournisseur de signature injoignable répond 503, rien n'étant consigné (ADR-0093)")
class SignaturesControllerTest {

    @Test
    @DisplayName("503, titre stable, et le détail dit qu'aucun acte n'a été consigné")
    void indisponible() {
        ProblemDetail probleme = new SignaturesController(null, null, null, null)
                .indisponible(new SignatureElectroniqueIndisponible("VinaSign ne répond pas; réessayez dans un moment."));

        assertThat(probleme.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(probleme.getTitle()).isEqualTo("Signature électronique indisponible");
        assertThat(probleme.getDetail()).isEqualTo("VinaSign ne répond pas; réessayez dans un moment. "
                + "Aucun acte n'a été consigné.");
    }
}
