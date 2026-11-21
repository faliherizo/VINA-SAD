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
                new VueChamp("delai", "integer", true, "3", 1L, 9L, List.of(), "delai"),
                new VueChamp("actif", "boolean", true, "true", null, null, List.of(), "actif"),
                new VueChamp("signature", "string", false, null, null, null, List.of(), "signature"),
                new VueChamp("moteur", "string", true, "local", null, null, List.of("local"), "moteur"),
                new VueChamp("fuseau", "string", true, "America/Toronto", null, null, List.of(), "fuseau"));
    }

    @Test
    @DisplayName("un champ se nomme par le libellé que la fonction donne à sa clé, sa clé sinon")
    void libelle() {
        SchemaDeConfiguration schema = new SchemaDeConfiguration(List.of(ChampDeConfiguration.booleen("actif", true),
                ChampDeConfiguration.entier("rang", 1, 9, 3)));

        assertThat(VueChamp.de(schema, cle -> cle.equals("actif") ? "Actif" : cle))
                .extracting(VueChamp::libelle).containsExactly("Actif", "rang");
        assertThat(VueChamp.de(schema)).extracting(VueChamp::libelle).containsExactly("actif", "rang");
    }
}
