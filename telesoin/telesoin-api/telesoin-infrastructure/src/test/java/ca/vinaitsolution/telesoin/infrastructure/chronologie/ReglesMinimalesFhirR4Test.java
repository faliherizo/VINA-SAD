package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Les règles minimales de FHIR R4 détectent ce qu'elles prétendent détecter : chaque altération d'un Bundle
 * valide produit la violation attendue. Sans cet essai, une règle muette passerait pour une preuve.
 */
@DisplayName("Règles minimales de FHIR R4 — chaque règle mord")
class ReglesMinimalesFhirR4Test {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private static ObjectNode valide() throws IOException {
        return (ObjectNode) JSON.readTree(new PaquetDuDossierFhir().produire(PaquetDuDossierFhirTest.peuple())
                .octets());
    }

    private static ObjectNode ressource(ObjectNode bundle, String type) {
        return (ObjectNode) StreamSupport.stream(bundle.get("entry").spliterator(), false)
                .map(entree -> entree.get("resource"))
                .filter(ressource -> ressource.get("resourceType").asString().equals(type)).findFirst().orElseThrow();
    }

    private static void attendre(Consumer<ObjectNode> alteration, String violation) throws IOException {
        ObjectNode bundle = valide();
        alteration.accept(bundle);
        assertThat(ReglesMinimalesFhirR4.violations(bundle)).anySatisfy(trouvee -> assertThat(trouvee)
                .contains(violation));
    }

    @Test
    @DisplayName("un Bundle produit est valide; des octets illisibles sont refusés")
    void valideEtIllisible() throws IOException {
        assertThat(ReglesMinimalesFhirR4.violations(valide())).isEmpty();
        assertThatThrownBy(() -> ReglesMinimalesFhirR4.violations("{".getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(JacksonException.class);
    }

    @Test
    @DisplayName("Bundle : type, identifiant, horodatage, entrées, Composition en tête, fullUrl")
    void bundle() throws IOException {
        attendre(bundle -> bundle.put("type", "collection"), "type attendu « document »");
        attendre(bundle -> bundle.remove("identifier"), "Bundle : system manquant");
        attendre(bundle -> bundle.put("timestamp", "2026-11-20"), "date-heure invalide : Bundle.timestamp");
        attendre(bundle -> bundle.put("id", "a b"), "Bundle : id absent ou non conforme");
        attendre(bundle -> bundle.remove("entry"), "Bundle : aucune entrée");
        attendre(bundle -> {
            ArrayNode entrees = (ArrayNode) bundle.get("entry");
            entrees.add(entrees.remove(0));
        }, "bdl-11");
        attendre(bundle -> ((ArrayNode) bundle.get("entry")).add(bundle.get("entry").get(1).deepCopy()), "bdl-7");
        attendre(bundle -> ((ObjectNode) bundle.get("entry").get(1)).put("fullUrl", "Patient/1"), "urn:uuid");
        attendre(bundle -> ((ObjectNode) bundle.get("entry").get(1).get("resource")).put("resourceType", "Inconnu"),
                "sans type connu");
        attendre(bundle -> ressource(bundle, "Patient").put("id", "autre"), "fullUrl et id discordants");
    }

    @Test
    @DisplayName("renvois non résolus, valeurs vides, dates invalides, codes présentés comme SNOMED CT")
    void contenu() throws IOException {
        attendre(bundle -> ressource(bundle, "Condition").putObject("subject").put("reference", "urn:uuid:inconnu"),
                "renvoi non résolu : urn:uuid:inconnu");
        attendre(bundle -> ressource(bundle, "Patient").putNull("gender"), "valeur vide ou nulle");
        attendre(bundle -> ressource(bundle, "Patient").put("gender", ""), "valeur vide ou nulle");
        attendre(bundle -> ressource(bundle, "Patient").putArray("telecom"), "valeur vide ou nulle");
        attendre(bundle -> ressource(bundle, "Patient").put("birthDate", "02/03/1941"), "date invalide");
        attendre(bundle -> ((ObjectNode) ressource(bundle, "Composition").get("type").get("coding").get(0))
                .put("system", "http://snomed.info/sct"), "code local présenté comme http://snomed.info/sct");
    }

    @Test
    @DisplayName("cardinalités requises et jeux de valeurs obligatoires, par type")
    void cardinalites() throws IOException {
        attendre(bundle -> ressource(bundle, "Condition").remove("subject"), "Condition : subject manquant");
        attendre(bundle -> ressource(bundle, "AllergyIntolerance").remove("patient"), "patient manquant");
        attendre(bundle -> ressource(bundle, "Composition").remove("subject"), "Composition : subject manquant");
        attendre(bundle -> ressource(bundle, "Composition").put("status", "draft"), "Composition : statut");
        attendre(bundle -> ressource(bundle, "MedicationStatement").put("status", "taken"), "statut hors du jeu");
        attendre(bundle -> ressource(bundle, "MedicationStatement").remove("medicationCodeableConcept"),
                "medication[x] manquant");
        attendre(bundle -> ((ObjectNode) ressource(bundle, "DocumentReference").get("content").get(0))
                .remove("attachment"), "DocumentReference.content : attachment manquant");
        attendre(bundle -> ((ObjectNode) ressource(bundle, "DocumentReference").get("content").get(0)
                .get("attachment")).remove("contentType"), "att-1");
        attendre(bundle -> ((ObjectNode) ressource(bundle, "DocumentReference").get("content").get(0)
                .get("attachment")).put("creation", "2026-11-05"), "date-heure invalide");
        attendre(bundle -> ressource(bundle, "Organization").remove("identifier"), "org-1");
    }

    @Test
    @DisplayName("sections : cmp-1, cmp-2, narratif XHTML et son statut")
    void sections() throws IOException {
        attendre(bundle -> {
            ObjectNode section = (ObjectNode) ressource(bundle, "Composition").get("section").get(0);
            section.remove("text");
            section.remove("entry");
        }, "cmp-1");
        attendre(bundle -> ((ObjectNode) ressource(bundle, "Composition").get("section").get(0))
                .set("emptyReason", JSON.createObjectNode().put("text", "x")), "cmp-2");
        attendre(bundle -> ((ObjectNode) ressource(bundle, "Composition").get("section").get(0).get("text"))
                .put("div", "<p>x</p>"), "div XHTML attendu");
        attendre(bundle -> ((ObjectNode) ressource(bundle, "Composition").get("section").get(0).get("text"))
                .put("status", "brouillon"), "narratif : statut");
    }

    @Test
    @DisplayName("une sous-section suffit à cmp-1")
    void sousSection() throws IOException {
        ObjectNode bundle = valide();
        ObjectNode section = (ObjectNode) ressource(bundle, "Composition").get("section").get(0);
        JsonNode texte = section.remove("text");
        section.remove("entry");
        section.putArray("section").addObject().set("text", texte);
        assertThat(ReglesMinimalesFhirR4.violations(bundle)).isEmpty();
    }
}
