package ca.vinaitsolution.telesoin.infrastructure.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Forme JSON figée d'une version publiée (FONC-T05)")
class JsonFigeTest {

    private final JsonFige json = new JsonFige();

    @Test
    @DisplayName("une liste et un dictionnaire triés s'écrivent et se relisent à l'identique, caractères spéciaux compris")
    void allerRetour() {
        String liste = json.liste(new TreeSet<>(List.of("b.lire", "a.lire")));
        String dictionnaire = json.dictionnaire(new TreeMap<>(Map.of("note", "« é,\" »\n", "moteur", "local")));

        assertThat(liste).isEqualTo("[\"a.lire\",\"b.lire\"]");
        assertThat(json.lireListe(liste)).containsExactly("a.lire", "b.lire");
        assertThat(dictionnaire).startsWith("{\"moteur\":\"local\"");
        assertThat(json.lireDictionnaire(dictionnaire)).containsExactly(Map.entry("moteur", "local"),
                Map.entry("note", "« é,\" »\n"));
        assertThat(json.lireListe("[ \"x\", \"y\" ]")).as("forme écrite par la reprise PostgreSQL")
                .containsExactly("x", "y");
    }

    @Test
    @DisplayName("un JSON altéré en base fait échouer la lecture plutôt que de rendre une version fausse")
    void altere() {
        assertThatThrownBy(() -> json.lireListe("[\"a\""))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("altéré");
        assertThatThrownBy(() -> json.lireDictionnaire("pas du json"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("altéré");
    }
}
