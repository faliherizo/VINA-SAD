package ca.vinaitsolution.telesoin.infrastructure.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.plateforme.LivraisonInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.NoteDeLivraison;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Notes de livraison lues dans le dépôt (FONC-S12)")
class NotesDeLivraisonRessourceTest {

    private static final ObjectMapper LECTEUR = JsonMapper.builderWithJackson2Defaults().build();

    @Test
    @DisplayName("lit les notes du fichier tenu dans le dépôt, chacune rattachée à son commit")
    void fichierDuDepot() throws Exception {
        List<NoteDeLivraison> notes = new NotesDeLivraisonRessource(LECTEUR, NotesDeLivraisonRessource.CHEMIN).toutes();

        assertThat(notes).isNotEmpty();
        assertThat(notes).extracting(NoteDeLivraison::commit).contains("cd2ac48", "1f50b5d");
        NoteDeLivraison securite = notes.stream().filter(note -> note.commit().equals("cd2ac48")).findFirst().orElseThrow();
        assertThat(securite.date()).isEqualTo(LocalDate.of(2026, 11, 17));
        assertThat(securite.references()).containsExactly("FONC-S08");
        assertThat(securite.titre()).startsWith("FONC-S08 : événements de sécurité");
    }

    @Test
    @DisplayName("empêche le démarrage si le fichier manque")
    void absent() {
        assertThatThrownBy(() -> new NotesDeLivraisonRessource(LECTEUR, "/fonc-s12/absent.json"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("introuvables");
    }

    @Test
    @DisplayName("empêche le démarrage si le fichier ne contient aucune note")
    void vide() {
        assertThatThrownBy(() -> new NotesDeLivraisonRessource(LECTEUR, "/fonc-s12/notes-vides.json"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("vides");
    }

    @Test
    @DisplayName("refuse une note qui ne nomme pas un commit")
    void malFormee() {
        assertThatThrownBy(() -> new NotesDeLivraisonRessource(LECTEUR, "/fonc-s12/notes-mal-formees.json"))
                .isInstanceOf(LivraisonInvalide.class);
    }
}
