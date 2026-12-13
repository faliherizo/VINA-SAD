package ca.vinaitsolution.telesoin.domain.facturationusagers;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Type de suivi et items du bordereau (US-630, B.2)")
class TypeDeSuiviEtBordereauTest {

    private static final LocalDate DEBUT = LocalDate.of(2027, 1, 31);

    @Test
    @DisplayName("court terme d'une semaine à trois mois, bornes comprises; long terme sinon")
    void deduction() {
        assertThat(TypeDeSuivi.deduit(DEBUT, DEBUT.plusDays(6))).isEqualTo(TypeDeSuivi.LONG_TERME);
        assertThat(TypeDeSuivi.deduit(DEBUT, DEBUT.plusDays(7))).isEqualTo(TypeDeSuivi.COURT_TERME);
        assertThat(TypeDeSuivi.deduit(DEBUT, LocalDate.of(2027, 4, 30))).isEqualTo(TypeDeSuivi.COURT_TERME);
        assertThat(TypeDeSuivi.deduit(DEBUT, LocalDate.of(2027, 5, 1))).isEqualTo(TypeDeSuivi.LONG_TERME);
    }

    @Test
    @DisplayName("un court terme dépasse trois mois le lendemain de son troisième mois")
    void depassement() {
        assertThat(TypeDeSuivi.depassementDuCourtTerme(LocalDate.of(2027, 1, 10))).isEqualTo(LocalDate.of(2027, 4, 11));
    }

    @Test
    @DisplayName("items 5 à 10 pour les utilisateurs, 11 (long terme) et 12 (court terme) pour les usagers")
    void items() {
        assertThat(ItemDuBordereau.du(ModeleDeLicence.UTILISATEURS)).extracting(ItemDuBordereau::numero)
                .containsExactly(5, 6, 7, 8, 9, 10);
        assertThat(ItemDuBordereau.du(ModeleDeLicence.USAGERS)).containsExactly(ItemDuBordereau.ITEM_11,
                ItemDuBordereau.ITEM_12);
        assertThat(ItemDuBordereau.pour(TypeDeSuivi.LONG_TERME)).isEqualTo(ItemDuBordereau.ITEM_11);
        assertThat(ItemDuBordereau.pour(TypeDeSuivi.COURT_TERME)).isEqualTo(ItemDuBordereau.ITEM_12);
        assertThat(ItemDuBordereau.ITEM_12.typeDeSuivi()).contains(TypeDeSuivi.COURT_TERME);
        assertThat(ItemDuBordereau.ITEM_5.typeDeSuivi()).isEmpty();
        assertThat(ItemDuBordereau.ITEM_5.modele()).isEqualTo(ModeleDeLicence.UTILISATEURS);
        assertThat(ModeleDeLicence.USAGERS.seFactureAuxUsagers()).isTrue();
        assertThat(ModeleDeLicence.UTILISATEURS.seFactureAuxUsagers()).isFalse();
    }
}
