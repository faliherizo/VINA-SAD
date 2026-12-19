package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.exc.InvalidFormatException;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Texte JSON sans caractère nul (TI-INJ-09, ADR-0145)")
class TexteSansCaractereNulTest {

    private final ObjectMapper lecteur = JsonMapper.builder().addModule(new TexteSansCaractereNul()).build();

    record Demande(String libelle) {
    }

    @Test
    @DisplayName("un texte ordinaire, accents, délimiteurs HL7 et retours compris, se lit tel quel; null reste null")
    void ordinaire() throws Exception {
        assertThat(lecteur.readValue("{\"libelle\":\"Été a|b^c~d\\\\e&f\\r\\n<script>\"}", Demande.class).libelle())
                .isEqualTo("Été a|b^c~d\\e&f\r\n<script>");
        assertThat(lecteur.readValue("{\"libelle\":null}", Demande.class).libelle()).isNull();
    }

    @Test
    @DisplayName("un caractère nul, dans un champ ou dans une valeur de dictionnaire, est refusé à la lecture")
    void caractereNul() {
        assertThatThrownBy(() -> lecteur.readValue("{\"libelle\":\"a\\u0000b\"}", Demande.class))
                .isInstanceOf(InvalidFormatException.class).hasMessageContaining("caractère nul");
        assertThatThrownBy(() -> lecteur.readValue("{\"cle\":\"\\u0000\"}",
                new tools.jackson.core.type.TypeReference<Map<String, String>>() { }))
                .isInstanceOf(InvalidFormatException.class);
    }
}
