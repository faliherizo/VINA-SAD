package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Échappement des cellules CSV des extractions (RFC 4180).
 *
 * <p>Ce qui est protégé : une note clinique contenant une virgule ou un guillemet ne décale pas les
 * colonnes du fichier remis à l'équipe d'évaluation.
 */
@DisplayName("Échappement CSV des extractions")
class EchappementCsvTest {

    @Test
    @DisplayName("une valeur absente devient une cellule vide")
    void absente() {
        assertThat(ExtractionController.echapper(null)).isEmpty();
    }

    @Test
    @DisplayName("une valeur simple est rendue telle quelle")
    void simple() {
        assertThat(ExtractionController.echapper("Saturation 92 %")).isEqualTo("Saturation 92 %");
    }

    @Test
    @DisplayName("virgule, guillemet, saut de ligne ou retour chariot imposent les guillemets")
    void caracteresSpeciaux() {
        assertThat(ExtractionController.echapper("Toux, fièvre")).isEqualTo("\"Toux, fièvre\"");
        assertThat(ExtractionController.echapper("Dit « ça va »\nmais \"fatiguée\""))
                .isEqualTo("\"Dit « ça va »\nmais \"\"fatiguée\"\"\"");
        assertThat(ExtractionController.echapper("ligne\rsuivante")).isEqualTo("\"ligne\rsuivante\"");
    }
}
