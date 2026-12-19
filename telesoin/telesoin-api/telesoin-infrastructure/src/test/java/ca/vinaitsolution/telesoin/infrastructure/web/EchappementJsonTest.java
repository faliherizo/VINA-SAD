package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Échappement JSON de l'extraction.
 *
 * <p>Ces cas ne se rencontrent pas dans un jeu de démonstration, et c'est précisément pourquoi ils
 * sont éprouvés ici : un motif d'alerte rédigé par une intervenante contient des guillemets
 * français, des virgules, parfois un retour à la ligne. Un échappement approximatif produit un
 * fichier que l'analyste ne découvre inexploitable qu'au moment de l'ouvrir — des semaines après
 * l'extraction, quand la période n'est plus reproductible à l'identique.
 *
 * <p>La vérification ne compare pas des chaînes : elle <strong>relit</strong> le résultat avec un
 * analyseur JSON et retrouve la valeur d'origine. C'est la seule façon de constater qu'aucune
 * information n'a été perdue en route.
 */
@DisplayName("Échappement JSON de l'extraction")
class EchappementJsonTest {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    @SuppressWarnings("unchecked")
    private static Map<String, Object> lire(String objet) throws Exception {
        return JSON.readValue(objet, Map.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "valeur ordinaire",
            "guillemets \"droits\" au milieu",
            "guillemets « français »",
            "virgule, point-virgule; et tabulation\tincluse",
            "barre oblique inverse \\ isolée",
            "retour\nà la ligne",
            "retour\r\nde Windows",
            "accents éàçùî et symbole °",
    })
    @DisplayName("toute valeur se relit à l'identique")
    void allerRetour(String valeur) throws Exception {
        String objet = ExtractionController.objetJson(List.of("champ"), List.of(valeur));

        assertThat(lire(objet).get("champ")).isEqualTo(valeur);
    }

    @Test
    @DisplayName("une valeur vide devient null, non une chaîne vide")
    void valeurVide() throws Exception {
        String objet = ExtractionController.objetJson(List.of("champ"), List.of(""));

        // En analyse, « pas de donnée » et « donnée vide » ne se traitent pas de la même façon,
        // et les confondre fausse toute moyenne.
        assertThat(lire(objet).get("champ")).isNull();
    }

    @Test
    @DisplayName("échappe les caractères de contrôle plutôt que de les recopier")
    void caracteresDeControle() throws Exception {
        String valeur = "avant\u0001après";

        String objet = ExtractionController.objetJson(List.of("champ"), List.of(valeur));

        // Un caractère de contrôle recopié tel quel rend le document invalide : la RFC 8259
        // l'interdit, et l'analyseur s'arrête au milieu du fichier.
        assertThat(objet).contains("\\u0001");
        assertThat(lire(objet).get("champ")).isEqualTo(valeur);
    }

    @Test
    @DisplayName("une colonne sans valeur reste présente, à null")
    void valeurManquante() throws Exception {
        String objet = ExtractionController.objetJson(List.of("un", "deux"), List.of("présent"));

        Map<String, Object> relu = lire(objet);

        // La colonne disparaîtrait sinon de certaines lignes seulement, et l'analyste conclurait à
        // un jeu de données irrégulier.
        assertThat(relu).containsEntry("un", "présent").containsKey("deux");
        assertThat(relu.get("deux")).isNull();
    }

    @Test
    @DisplayName("les en-têtes sont échappés comme les valeurs")
    void entetesEchappes() throws Exception {
        String objet = ExtractionController.objetJson(List.of("champ \"étrange\""),
                List.of("valeur"));

        assertThat(lire(objet)).containsEntry("champ \"étrange\"", "valeur");
    }

    @Test
    @DisplayName("échappe chaque caractère que la RFC 8259 impose")
    void tousLesEchappements() {
        assertThat(ExtractionController.chaineJson("\"")).isEqualTo("\"\\\"\"");
        assertThat(ExtractionController.chaineJson("\\")).isEqualTo("\"\\\\\"");
        assertThat(ExtractionController.chaineJson("\n")).isEqualTo("\"\\n\"");
        assertThat(ExtractionController.chaineJson("\r")).isEqualTo("\"\\r\"");
        assertThat(ExtractionController.chaineJson("\t")).isEqualTo("\"\\t\"");
        assertThat(ExtractionController.chaineJson("\b")).isEqualTo("\"\\b\"");
        assertThat(ExtractionController.chaineJson("\f")).isEqualTo("\"\\f\"");
    }
}
