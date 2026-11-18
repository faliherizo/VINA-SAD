package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.referentiel.EchangerLesReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.ReferentielInvalide;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("CSV des référentiels : aller-retour fidèle, formules neutralisées (DYN-03)")
class CsvDesReferentielsTest {

    @Test
    @DisplayName("un aller-retour rend chaque valeur intacte, formules et caractères spéciaux compris")
    void allerRetour() {
        EchangerLesReferentiels.Tableau tableau = new EchangerLesReferentiels.Tableau(
                List.of("code", "libelle_fr", "libelle_en"),
                List.of(List.of("A", "=SOMME(A1)", "Ligne\nnouvelle"),
                        List.of("B", "Virgule, \"guillemets\"; point-virgule", "")));
        String csv = CsvDesReferentiels.ecrire(tableau);

        assertThat(csv).contains("'=SOMME(A1)");
        List<EchangerLesReferentiels.LigneLue> lues = CsvDesReferentiels.lire("\uFEFF" + csv);
        assertThat(lues).extracting(EchangerLesReferentiels.LigneLue::numero).containsExactly(2, 3);
        assertThat(lues.get(0).champs()).containsEntry("libelle_fr", "=SOMME(A1)")
                .containsEntry("libelle_en", "Ligne\nnouvelle");
        assertThat(lues.get(1).champs()).containsEntry("libelle_fr", "Virgule, \"guillemets\"; point-virgule")
                .containsEntry("libelle_en", "");
    }

    @Test
    @DisplayName("lit un fichier de tableur français (points-virgules), sans fin de ligne finale, et saute les lignes vides")
    void tableurFrancais() {
        List<EchangerLesReferentiels.LigneLue> lues = CsvDesReferentiels.lire(
                "Code;Libelle_FR;actif\r\nSOINS;Soins;oui\r\n;;\r\nAIDE;'Aide;non");
        assertThat(lues).hasSize(2);
        assertThat(lues.get(1).numero()).isEqualTo(4);
        assertThat(lues.get(1).champs()).isEqualTo(Map.of("code", "AIDE", "libelle_fr", "'Aide", "actif", "non"));
        assertThat(CsvDesReferentiels.lire("code,libelle_fr\nX").getFirst().champs())
                .as("cellule manquante : vide").containsEntry("libelle_fr", "");
        assertThat(CsvDesReferentiels.lire("code,libelle_fr")).isEmpty();
    }

    @Test
    @DisplayName("refuse un fichier vide ou tronqué au milieu d'une cellule encadrée")
    void refus() {
        assertThatThrownBy(() -> CsvDesReferentiels.lire("")).isInstanceOf(ReferentielInvalide.class)
                .hasMessageContaining("vide");
        assertThatThrownBy(() -> CsvDesReferentiels.lire("code,libelle_fr\nA,\"non refermé"))
                .isInstanceOf(ReferentielInvalide.class).hasMessageContaining("Guillemet");
        assertThat(CsvDesReferentiels.cellule("-1")).isEqualTo("'-1");
        assertThat(CsvDesReferentiels.cellule("")).isEmpty();
    }
}
