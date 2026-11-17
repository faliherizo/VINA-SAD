package ca.vinaitsolution.telesoin.domain.partage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@DisplayName("Numéro d'assurance maladie")
class NumeroAssuranceMaladieTest {

    private static final String NAM_MASCULIN = "TREM55031202";
    private static final String NAM_FEMININ = "BOUM48610709";

    @Nested
    @DisplayName("Validation du chiffre de contrôle")
    class Validation {

        @ParameterizedTest
        @ValueSource(strings = {NAM_MASCULIN, NAM_FEMININ, "LAVJ72062508"})
        @DisplayName("accepte un numéro dont le chiffre de contrôle est exact")
        void accepteUnNumeroValide(String nam) {
            assertThat(NumeroAssuranceMaladie.estValide(nam)).isTrue();
        }

        @Test
        @DisplayName("refuse un numéro dont le chiffre de contrôle est faux")
        void refuseUnChiffreDeControleFaux() {
            assertThatThrownBy(() -> new NumeroAssuranceMaladie("TREM55031203"))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("chiffre de contrôle");
        }

        @ParameterizedTest
        @ValueSource(strings = {"TREM5503120", "TREM550312021", "TRE55031202X", "12345503120 2", ""})
        @DisplayName("refuse un numéro mal formé")
        void refuseUnNumeroMalForme(String nam) {
            assertThat(NumeroAssuranceMaladie.estValide(nam)).isFalse();
        }

        @Test
        @DisplayName("refuse un mois encodé impossible")
        void refuseUnMoisImpossible() {
            assertThat(NumeroAssuranceMaladie.estValide("TREM55991202")).isFalse();
        }

        @Test
        @DisplayName("refuse un jour impossible")
        void refuseUnJourImpossible() {
            assertThat(NumeroAssuranceMaladie.estValide("TREM55033902")).isFalse();
        }

        @Test
        @DisplayName("refuse une valeur nulle sans lever d'exception")
        void refuseUneValeurNulle() {
            assertThat(NumeroAssuranceMaladie.estValide(null)).isFalse();
        }
    }

    @Nested
    @DisplayName("Normalisation")
    class Normalisation {

        @Test
        @DisplayName("accepte la saisie avec séparateurs, comme le masque du socle existant la produit")
        void accepteLesSeparateurs() {
            NumeroAssuranceMaladie nam = new NumeroAssuranceMaladie("trem-5503-1202");
            assertThat(nam.valeur()).isEqualTo(NAM_MASCULIN);
        }

        @Test
        @DisplayName("met en majuscules et retire les espaces")
        void metEnMajuscules() {
            assertThat(NumeroAssuranceMaladie.normaliser(" trem 5503 1202 ")).isEqualTo(NAM_MASCULIN);
        }

        @Test
        @DisplayName("formate en groupes de quatre pour l'affichage")
        void formatePourAffichage() {
            assertThat(new NumeroAssuranceMaladie(NAM_MASCULIN).formate()).isEqualTo("TREM-5503-1202");
        }
    }

    @Nested
    @DisplayName("Sexe encodé")
    class Sexe {

        @Test
        @DisplayName("détecte un numéro féminin au mois majoré de cinquante")
        void detecteLeFeminin() {
            assertThat(new NumeroAssuranceMaladie(NAM_FEMININ).estFeminin()).isTrue();
        }

        @Test
        @DisplayName("détecte un numéro masculin")
        void detecteLeMasculin() {
            assertThat(new NumeroAssuranceMaladie(NAM_MASCULIN).estFeminin()).isFalse();
        }
    }

    @Test
    @DisplayName("deux numéros identiques sont égaux — c'est un objet valeur")
    void deuxNumerosIdentiquesSontEgaux() {
        assertThat(new NumeroAssuranceMaladie("TREM-5503-1202"))
                .isEqualTo(new NumeroAssuranceMaladie(NAM_MASCULIN));
    }
}
