package ca.vinaitsolution.telesoin.domain.signature;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * ADR-0209 — l'usager, ou son représentant légal, signe sur place chez le fournisseur : son nom est déclaré, sa qualité
 * est un code du référentiel du fournisseur, et c'est l'intervenant présent que Télésoin atteste.
 */
@DisplayName("Signataire sur place (critère 7.6, ADR-0209)")
class SignataireSurPlaceTest {

    private static final SignataireAtteste INTERVENANTE = new SignataireAtteste("inf.roy", "Julie Roy",
            new PreuveDAuthentification(Instant.EPOCH, Set.of("pwd")));

    @Test
    @DisplayName("l'usager signe en son nom; c'est l'intervenante présente qui est attestée")
    void usager() {
        SignataireSurPlace usager = new SignataireSurPlace(" Léo Roy ", QualiteSurPlace.USAGER, Optional.of("  "),
                INTERVENANTE);

        assertThat(usager.nom()).isEqualTo("Léo Roy");
        assertThat(usager.represente()).isEmpty();
        assertThat(usager.atteste()).isSameAs(INTERVENANTE);
        assertThat(INTERVENANTE.atteste()).isSameAs(INTERVENANTE);
        assertThat(QualiteSurPlace.USAGER.representeQuelquUn()).isFalse();
    }

    @Test
    @DisplayName("le représentant légal nomme la personne qu'il représente, et l'usager n'en nomme aucune")
    void representant() {
        SignataireSurPlace representant = new SignataireSurPlace("Julie Roy", QualiteSurPlace.REPRESENTANT_LEGAL,
                Optional.of(" Léo Roy "), INTERVENANTE);

        assertThat(representant.represente()).contains("Léo Roy");
        assertThat(QualiteSurPlace.REPRESENTANT_LEGAL.code()).isEqualTo("representant-legal");
        assertThatThrownBy(() -> new SignataireSurPlace("Julie Roy", QualiteSurPlace.REPRESENTANT_LEGAL, null,
                INTERVENANTE)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("représente");
        assertThatThrownBy(() -> new SignataireSurPlace("Léo Roy", QualiteSurPlace.USAGER, Optional.of("Julie"),
                INTERVENANTE)).hasMessageContaining("propre nom");
        assertThatThrownBy(() -> new SignataireSurPlace("Julie Roy", QualiteSurPlace.REPRESENTANT_LEGAL,
                Optional.of("x".repeat(201)), INTERVENANTE)).hasMessageContaining("200 caractères");
    }

    @Test
    @DisplayName("refusé : un nom vide ou trop long, une qualité hors code, sans qualité ni intervenant présent")
    void refuse() {
        assertThatThrownBy(() -> new SignataireSurPlace(" ", QualiteSurPlace.USAGER, Optional.empty(), INTERVENANTE))
                .hasMessageContaining("200 caractères");
        assertThatThrownBy(() -> new SignataireSurPlace(null, QualiteSurPlace.USAGER, Optional.empty(), INTERVENANTE))
                .hasMessageContaining("200 caractères");
        assertThatThrownBy(() -> new SignataireSurPlace("x".repeat(201), QualiteSurPlace.USAGER, Optional.empty(),
                INTERVENANTE)).hasMessageContaining("200 caractères");
        assertThatThrownBy(() -> new QualiteSurPlace("Usager")).hasMessageContaining("Qualité");
        assertThatThrownBy(() -> new QualiteSurPlace(null)).hasMessageContaining("Qualité");
        assertThatThrownBy(() -> new SignataireSurPlace("Léo", null, Optional.empty(), INTERVENANTE))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new SignataireSurPlace("Léo", QualiteSurPlace.USAGER, Optional.empty(), null))
                .isInstanceOf(NullPointerException.class);
    }
}
