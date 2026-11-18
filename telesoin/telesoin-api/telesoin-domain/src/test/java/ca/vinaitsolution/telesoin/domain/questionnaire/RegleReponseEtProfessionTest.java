package ca.vinaitsolution.telesoin.domain.questionnaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Bornes des règles de suite (les professions sont devenues un référentiel, FONC-T03).
 *
 * <p>Une règle mal renseignée a un défaut caractéristique : elle
 * <strong>ne fait rien</strong>, et personne ne s'en aperçoit. Une règle sans réponse déclenchante
 * ne se déclenche jamais. Les bornes sont donc vérifiées une par une plutôt que par un cas passant
 * unique.
 */
@DisplayName("Règles de suite")
class RegleReponseEtProfessionTest {

    @Nested
    @DisplayName("Bornes d'une règle de suite")
    class Bornes {

        @Test
        @DisplayName("refuse un code qui n'en est pas un")
        void codeInvalide() {
            assertThatThrownBy(() -> RegleReponse.siLaReponseEst("règle 1", "Q", "OUI", "Rappeler"))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse un code absent")
        void codeAbsent() {
            assertThatThrownBy(() -> RegleReponse.siLaReponseEst(null, "Q", "OUI", "Rappeler"))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse une règle sans question")
        void questionAbsente() {
            assertThatThrownBy(() -> RegleReponse.siLaReponseEst("R1", "  ", "OUI", "Rappeler"))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("ignore les valeurs vides, et refuse s'il n'en reste aucune")
        void valeursVides() {
            assertThatThrownBy(() -> new RegleReponse("R1", "Q", Set.of("  ", ""), "Rappeler",
                    Duration.ofHours(2)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déclenchante");
        }

        @Test
        @DisplayName("refuse une consigne trop longue à lire dans une file")
        void consigneTropLongue() {
            assertThatThrownBy(() -> new RegleReponse("R1", "Q", Set.of("OUI"), "x".repeat(201),
                    Duration.ofHours(2)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("200");
        }

        @Test
        @DisplayName("refuse un délai nul ou négatif")
        void delaiNonPositif() {
            assertThatThrownBy(() -> new RegleReponse("R1", "Q", Set.of("OUI"), "Rappeler",
                    Duration.ZERO))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleReponse("R1", "Q", Set.of("OUI"), "Rappeler",
                    Duration.ofHours(-1)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("retient le délai par défaut quand aucun n'est fixé")
        void delaiParDefaut() {
            RegleReponse regle = new RegleReponse("R1", "Q", Set.of("OUI"), "Rappeler", null);

            assertThat(regle.delai()).isEqualTo(RegleReponse.DELAI_PAR_DEFAUT);
        }

        @Test
        @DisplayName("ne se déclenche pas sans réponse")
        void sansReponse() {
            RegleReponse regle = RegleReponse.siLaReponseEst("R1", "Q", "OUI", "Rappeler");

            assertThat(regle.seDeclenchePour(Map.of())).isFalse();
            assertThat(regle.seDeclenchePour(null)).isFalse();
        }

        @Test
        @DisplayName("accepte une consigne de longueur limite")
        void consigneALaLimite() {
            assertThatCode(() -> new RegleReponse("R1", "Q", Set.of("OUI"), "x".repeat(200),
                    Duration.ofDays(30)))
                    .doesNotThrowAnyException();
        }
    }

    @Nested
    @DisplayName("Conditions d'affichage")
    class Conditions {

        @Test
        @DisplayName("refuse une condition sans question")
        void sansQuestion() {
            assertThatThrownBy(() -> new ConditionAffichage("  ", Set.of("OUI")))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("n'est pas satisfaite sans réponse")
        void sansReponse() {
            ConditionAffichage condition = ConditionAffichage.siLaReponseEst("Q", "OUI");

            assertThat(condition.estSatisfaitePar(null)).isFalse();
            assertThat(condition.estSatisfaitePar(Map.of())).isFalse();
            assertThat(condition.estSatisfaitePar(Map.of("Q", "NON"))).isFalse();
            assertThat(condition.estSatisfaitePar(Map.of("Q", "OUI"))).isTrue();
        }

        @Test
        @DisplayName("se décrit en une phrase lisible")
        void description() {
            ConditionAffichage condition = new ConditionAffichage("ESSOUFFLEMENT",
                    Set.of("UN_PEU_PLUS", "BEAUCOUP_PLUS"));

            // L'auteur du questionnaire doit relire sa règle sans la déduire d'une structure.
            assertThat(condition.description()).contains("ESSOUFFLEMENT").contains(" ou ");
        }
    }
}
