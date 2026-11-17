package ca.vinaitsolution.telesoin.domain.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * Le catalogue des jeux de données remis à l'équipe d'évaluation.
 *
 * <p>Ces exports sont livrés à des tiers qui n'ont pas accès au code : une colonne sans description
 * ou un en-tête vide leur laisse un fichier qu'ils ne savent pas interpréter, et la question
 * revient des semaines plus tard.
 */
@DisplayName("Catalogue des jeux de données")
class JeuDeDonneesTest {

    @ParameterizedTest
    @EnumSource(JeuDeDonnees.class)
    @DisplayName("chaque jeu porte un nom, une description et au moins une colonne décrite")
    void chaqueJeuEstDocumente(JeuDeDonnees jeu) {
        assertThat(jeu.nom()).isNotBlank();
        assertThat(jeu.description()).isNotBlank();
        assertThat(jeu.colonnes()).isNotEmpty();
        assertThat(jeu.colonnes()).allSatisfy(colonne -> {
            assertThat(colonne.nom()).isNotBlank();
            assertThat(colonne.description()).isNotBlank();
            assertThat(colonne.type()).isNotBlank();
        });
    }

    @ParameterizedTest
    @EnumSource(JeuDeDonnees.class)
    @DisplayName("les en-têtes reprennent les noms de colonnes, dans l'ordre")
    void entetesSuiventLesColonnes(JeuDeDonnees jeu) {
        assertThat(jeu.entetes())
                .containsExactlyElementsOf(jeu.colonnes().stream().map(
                        JeuDeDonnees.Colonne::nom).toList());
    }

    @Test
    @DisplayName("un jeu se retrouve par son nom, quelle que soit la casse")
    void parNomInsensibleALaCasse() {
        assertThat(JeuDeDonnees.parNom("mesures")).isEqualTo(JeuDeDonnees.MESURES);
        assertThat(JeuDeDonnees.parNom("MESURES")).isEqualTo(JeuDeDonnees.MESURES);
        assertThat(JeuDeDonnees.parNom("Alertes")).isEqualTo(JeuDeDonnees.ALERTES);
    }

    @Test
    @DisplayName("un nom inconnu est refusé plutôt que servi à vide")
    void parNomInconnu() {
        /*
         * Rendre un fichier vide pour un nom mal orthographié serait pire qu'une erreur :
         * l'évaluateur conclurait à l'absence de données.
         */
        assertThatThrownBy(() -> JeuDeDonnees.parNom("mesure"))
                .isInstanceOf(RessourceIntrouvable.class)
                .hasMessageContaining("mesure");
        assertThatThrownBy(() -> JeuDeDonnees.parNom(null))
                .isInstanceOf(RessourceIntrouvable.class);
    }
}
