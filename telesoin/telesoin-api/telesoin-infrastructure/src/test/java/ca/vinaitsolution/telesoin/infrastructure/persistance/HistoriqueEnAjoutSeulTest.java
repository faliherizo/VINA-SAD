package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Historique en ajout seul (FONC-T02)")
class HistoriqueEnAjoutSeulTest {

    @Test
    @DisplayName("seules les lignes qui suivent celles déjà en base sont à écrire")
    void seulesLesNouvelles() {
        assertThat(HistoriqueEnAjoutSeul.aAjouter(List.of("generee", "consultee", "fermee"), 1))
                .containsExactly("consultee", "fermee");
    }

    @Test
    @DisplayName("un historique neuf s'écrit en entier; un historique inchangé n'écrit rien")
    void neufOuInchange() {
        assertThat(HistoriqueEnAjoutSeul.aAjouter(List.of("generee"), 0)).containsExactly("generee");
        assertThat(HistoriqueEnAjoutSeul.aAjouter(List.of("generee"), 1)).isEmpty();
    }

    @Test
    @DisplayName("un historique plus court que la base est refusé : l'écrire effacerait des lignes")
    void raccourciRefuse() {
        assertThatThrownBy(() -> HistoriqueEnAjoutSeul.aAjouter(List.of("generee"), 2))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("raccourci");
    }
}
