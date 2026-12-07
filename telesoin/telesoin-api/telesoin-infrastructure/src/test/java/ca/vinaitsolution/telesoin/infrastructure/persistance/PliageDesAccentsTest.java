package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-601 (Devis 3.3) : le terme cherché se plie par la table même que la base applique à ses colonnes. */
class PliageDesAccentsTest {

    @Test
    @DisplayName("Les accents tombent, minuscules comme majuscules; le reste passe en minuscules, tel quel")
    void plier() {
        assertThat(PliageDesAccents.plier("Bélanger")).isEqualTo("belanger");
        assertThat(PliageDesAccents.plier("HÉLÈNE CÔTÉ-NOËL")).isEqualTo("helene cote-noel");
        assertThat(PliageDesAccents.plier("François Saint-Jérôme, Ÿ")).isEqualTo("francois saint-jerome, y");
        assertThat(PliageDesAccents.plier("12, rue % _")).isEqualTo("12, rue % _");
        assertThat(PliageDesAccents.plier("Œuvre")).as("ligature hors table").isEqualTo("œuvre");
    }

    @Test
    @DisplayName("Chaque lettre accentuée a sa lettre de base au même rang, sans accent")
    void tableAuMemeRang() {
        assertThat(PliageDesAccents.ACCENTUEES).hasSameSizeAs(PliageDesAccents.DE_BASE);
        assertThat(PliageDesAccents.DE_BASE).matches("[a-z]+");
        for (int rang = 0; rang < PliageDesAccents.ACCENTUEES.length(); rang++) {
            String decompose = java.text.Normalizer.normalize(
                    String.valueOf(PliageDesAccents.ACCENTUEES.charAt(rang)), java.text.Normalizer.Form.NFD);
            assertThat(decompose.substring(0, 1).toLowerCase(java.util.Locale.ROOT))
                    .isEqualTo(String.valueOf(PliageDesAccents.DE_BASE.charAt(rang)));
        }
    }

    @Test
    @DisplayName("L'expression SQL plie la colonne avant de la mettre en minuscules, par translate (PostgreSQL, Oracle, SQL Server)")
    void expressionSql() {
        assertThat(PliageDesAccents.colonne("u.nom"))
                .isEqualTo("lower(translate(u.nom, '" + PliageDesAccents.ACCENTUEES + "', '"
                        + PliageDesAccents.DE_BASE + "'))");
    }
}
