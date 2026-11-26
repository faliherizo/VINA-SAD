package ca.vinaitsolution.telesoin.domain.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Critères 4.2 et 6.4 du Devis (ADR-0118) : le plan lu sur l'appareil a toujours un titre et une version. */
@DisplayName("Plan d'intervention emporté en tournée (critères 4.2 et 6.4)")
class PlanDeTourneeTest {

    private static final LocalDate DEPUIS = LocalDate.of(2027, 1, 1);
    private static final PlanDeTournee.Element ELEMENT = new PlanDeTournee.Element("Chutes", "Aucune chute",
            "Barres d'appui", null, "Marche sans aide");

    @ParameterizedTest(name = "titre « {0} »")
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    @DisplayName("un plan sans titre est refusé")
    void sansTitre(String titre) {
        assertThatThrownBy(() -> new PlanDeTournee("PTI", titre, 1, DEPUIS, List.of()))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Un plan de tournée a son titre et sa version.");
    }

    @ParameterizedTest(name = "version {0}")
    @ValueSource(ints = {0, -1})
    @DisplayName("un plan sans version positive est refusé")
    void sansVersion(int version) {
        assertThatThrownBy(() -> new PlanDeTournee("PTI", "Plan SAD", version, DEPUIS, List.of()))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("la première version d'un plan titré est acceptée")
    void versionUne() {
        assertThat(new PlanDeTournee("PTI", "Plan SAD", 1, DEPUIS, List.of(ELEMENT)).elements())
                .containsExactly(ELEMENT);
    }

    @Test
    @DisplayName("sans éléments transmis, le plan n'en compte aucun")
    void elementsAbsents() {
        assertThat(new PlanDeTournee("PTI", "Plan SAD", 2, DEPUIS, null).elements()).isEmpty();
    }

    @Test
    @DisplayName("les éléments sont figés : la liste transmise peut changer sans toucher le plan")
    void elementsFiges() {
        List<PlanDeTournee.Element> transmis = new ArrayList<>(List.of(ELEMENT));
        PlanDeTournee plan = new PlanDeTournee("PTI", "Plan SAD", 1, DEPUIS, transmis);

        transmis.clear();

        assertThat(plan.elements()).containsExactly(ELEMENT);
        assertThatThrownBy(() -> plan.elements().add(ELEMENT)).isInstanceOf(UnsupportedOperationException.class);
    }
}
