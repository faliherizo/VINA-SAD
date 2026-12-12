package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("US-636 — une valeur déclarée que la plateforme n'offre pas (ADR-0242)")
class ValeurDeParametreNonOfferteTest {

    @Test
    @DisplayName("le refus nomme la valeur, le paramètre et les valeurs offertes, sous sa clé de traduction")
    void refus() {
        ValeurDeParametreNonOfferte refus = new ValeurDeParametreNonOfferte("signatureFournisseur", "vinasign",
                List.of("plateforme", "interne"));

        assertThat(refus).isInstanceOf(ConfigurationInvalide.class);
        assertThat(refus.getMessage()).isEqualTo("« vinasign » n'est pas offert sur cette plateforme pour "
                + "« signatureFournisseur » : choisissez l'une des valeurs [plateforme, interne].");
        assertThat(refus.motif().orElseThrow().cle()).isEqualTo("refus.domaine.plateforme.valeur-non-offerte");
    }
}
