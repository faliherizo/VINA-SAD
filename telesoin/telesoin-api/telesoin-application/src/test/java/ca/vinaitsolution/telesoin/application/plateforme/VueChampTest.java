package ca.vinaitsolution.telesoin.application.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.plateforme.ChampDeConfiguration;
import ca.vinaitsolution.telesoin.domain.plateforme.SchemaDeConfiguration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Champ rendu sous son type JSON Schema (DYN-SA-05)")
class VueChampTest {

    @Test
    @DisplayName("entier → integer, booléen → boolean, texte, choix et fuseau → string avec leurs choix")
    void types() {
        List<VueChamp> champs = VueChamp.de(new SchemaDeConfiguration(List.of(
                ChampDeConfiguration.entier("delai", 1, 9, 3),
                ChampDeConfiguration.booleen("actif", true),
                ChampDeConfiguration.texteFacultatif("signature"),
                ChampDeConfiguration.choix("moteur", "local", "local"),
                ChampDeConfiguration.fuseau("fuseau", "America/Toronto"))));

        assertThat(champs).containsExactly(
                new VueChamp("delai", "integer", true, "3", 1L, 9L, List.of()),
                new VueChamp("actif", "boolean", true, "true", null, null, List.of()),
                new VueChamp("signature", "string", false, null, null, null, List.of()),
                new VueChamp("moteur", "string", true, "local", null, null, List.of("local")),
                new VueChamp("fuseau", "string", true, "America/Toronto", null, null, List.of()));
    }
}
