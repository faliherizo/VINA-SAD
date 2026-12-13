package ca.vinaitsolution.telesoin.domain.facturationusagers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Montant exact et mois de facturation (US-630, ADR-0250)")
class MontantEtMoisTest {

    @Nested
    @DisplayName("Montant")
    class UnMontant {

        @Test
        @DisplayName("s'écrit au cent, deux décimales, sans flottant")
        void auCent() {
            assertThat(Montant.de("1234.5")).hasToString("1234.50");
            assertThat(Montant.de(" 0 ")).isEqualTo(Montant.ZERO);
            assertThat(Montant.de("0.1").plus(Montant.de("0.2"))).hasToString("0.30");
            assertThat(new Montant(new BigDecimal("12.300"))).hasToString("12.30");
        }

        @Test
        @DisplayName("refuse le négatif, le milliardième de trop, l'illisible et le sous-cent")
        void refus() {
            assertThatThrownBy(() -> Montant.de("-1")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("positif ou nul");
            assertThatThrownBy(() -> Montant.de("1000000000000")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Montant(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> Montant.de("1.005")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("au cent");
            assertThatThrownBy(() -> Montant.de("douze")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("en chiffres");
            assertThatThrownBy(() -> Montant.de(null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("la mensualité multiplie avant de diviser par douze, et n'arrondit qu'une fois, demi vers le haut")
        void mensualite() {
            Montant annuel = Montant.de("100.00");
            assertThat(annuel.mensualite(1)).hasToString("8.33");
            assertThat(annuel.mensualite(3)).hasToString("25.00");
            assertThat(Montant.de("0.06").mensualite(1)).hasToString("0.01");
            assertThat(Montant.de("0.05").mensualite(1)).hasToString("0.00");
            assertThat(annuel.mensualite(0)).isEqualTo(Montant.ZERO);
            assertThatThrownBy(() -> annuel.mensualite(-1)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("la déduction ne passe jamais sous zéro")
        void deduction() {
            assertThat(Montant.de("10").moins(Montant.de("10")).estNul()).isTrue();
            assertThat(Montant.de("10").moins(Montant.de("2.5"))).hasToString("7.50");
            assertThat(Montant.de("1").estNul()).isFalse();
            assertThatThrownBy(() -> Montant.de("1").moins(Montant.de("1.01"))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("ne dépasse jamais");
            assertThat(Montant.de("1").compareTo(Montant.de("2"))).isNegative();
        }
    }

    @Nested
    @DisplayName("Mois de facturation")
    class UnMois {

        @Test
        @DisplayName("s'écrit AAAA-MM et connaît ses jours")
        void jours() {
            MoisDeFacturation fevrier = MoisDeFacturation.de("2028-02");
            assertThat(fevrier.premierJour()).isEqualTo(LocalDate.of(2028, 2, 1));
            assertThat(fevrier.dernierJour()).isEqualTo(LocalDate.of(2028, 2, 29));
            assertThat(fevrier.precedent()).hasToString("2028-01");
            assertThat(fevrier.contient(LocalDate.of(2028, 2, 15))).isTrue();
            assertThat(fevrier.contient(LocalDate.of(2028, 3, 1))).isFalse();
            assertThat(MoisDeFacturation.contenant(LocalDate.of(2028, 2, 3))).isEqualTo(fevrier);
            assertThat(fevrier.estApres(fevrier.precedent())).isTrue();
            assertThat(fevrier.compareTo(fevrier.precedent())).isPositive();
        }

        @Test
        @DisplayName("refuse l'illisible et l'invraisemblable")
        void refus() {
            assertThatThrownBy(() -> MoisDeFacturation.de("2028-13")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("AAAA-MM");
            assertThatThrownBy(() -> MoisDeFacturation.de(null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MoisDeFacturation(YearMonth.of(1999, 12)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MoisDeFacturation(YearMonth.of(2201, 1)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new MoisDeFacturation(null)).isInstanceOf(RegleMetierViolee.class);
        }
    }
}
