package ca.vinaitsolution.telesoin.bdd.plans;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Gabarits de plan, de bout en bout » (US-537, CE-01 à CE-07, ADR-0142). Le gabarit importé est le
 * fichier de départ du dépôt, lu tel quel; les requêtes portent l'identité par les en-têtes du profil
 * {@code test-postgres}.
 */
public class EtapesDesGabaritsDePlan {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Path DEPART = Path.of("..", "..", "gabarits-de-plan");
    private static final String GABARITS = "/api/plans-d-intervention/gabarits";

    private final MockMvc mvc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private String plan;
    private String usager;
    private MockHttpServletResponse reponse;

    public EtapesDesGabaritsDePlan(MockMvc mvc, CatalogueDesModules catalogue, DepotModulesDuTenant modules,
                                   DepotEtablissements registre) {
        this.mvc = mvc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf pour les gabarits de plan")
    public void etablissementNeuf() {
        ici = etablissements.nouveau();
    }

    @Quand("le pilotage lit les gabarits de plan")
    public void lireCommePilote() throws Exception {
        executer(comme(get(GABARITS), "ROLE_TS_PILOTAGE"));
    }

    @Quand("l'intervenante lit les gabarits de plan")
    public void lireCommeIntervenante() throws Exception {
        executer(comme(get(GABARITS), "ROLE_TS_INTERVENANT"));
    }

    @Quand("le pilotage demande l'aperçu du gabarit de départ {string}")
    public void apercu(String fichier) throws Exception {
        executer(comme(post(GABARITS + "/apercu"), "ROLE_TS_PILOTAGE").content(Files.readString(DEPART.resolve(fichier))));
    }

    @Quand("le pilotage importe le gabarit de départ {string}")
    public void importer(String fichier) throws Exception {
        executer(comme(post(GABARITS), "ROLE_TS_PILOTAGE").content(Files.readString(DEPART.resolve(fichier))));
    }

    @Etantdonné("le gabarit de départ {string} importé")
    public void importe(String fichier) throws Exception {
        importer(fichier);
        statut(201);
    }

    @Quand("le pilotage importe un fichier au format {string}")
    public void autreFormat(String format) throws Exception {
        executer(comme(post(GABARITS), "ROLE_TS_PILOTAGE").content(Files.readString(DEPART.resolve("pti-oiiq.json"))
                .replace("telesoin.gabarit-de-plan/1", format)));
    }

    @Quand("le pilotage active {string} version {int} pour le PTI")
    public void activer(String code, int version) throws Exception {
        executer(comme(put(GABARITS + "/activations/" + pti()), "ROLE_TS_PILOTAGE")
                .content(JSON.writeValueAsString(Map.of("code", code, "version", version))));
    }

    @Quand("l'intervenante ouvre un PTI avec le constat {string}")
    public void ouvrirAvecConstat(String probleme) throws Exception {
        ouvrir(Map.of("section", "constats", "inscriteLe", LocalDate.now().toString(), "initiales", "JT",
                "valeurs", Map.of("probleme-ou-besoin", probleme)));
    }

    @Quand("l'intervenante ouvre un PTI avec la seule directive {string}")
    public void ouvrirAvecDirective(String directive) throws Exception {
        ouvrir(Map.of("section", "directives", "inscriteLe", LocalDate.now().toString(), "initiales", "JT",
                "valeurs", Map.of("constat", "1", "directive", directive)));
    }

    @Alors("le gabarit répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Et("aucune version de gabarit n'existe")
    public void aucuneVersion() throws Exception {
        assertThat(lire(comme(get(GABARITS), "ROLE_TS_PILOTAGE")).get("versions")).isEmpty();
    }

    @Et("le PTI ne suit aucun gabarit")
    public void ptiLibre() throws Exception {
        assertThat(lire(comme(get("/api/plans-d-intervention/types/" + pti() + "/gabarit"), "ROLE_TS_INTERVENANT"))
                .path("gabarit").isMissingNode()).as("sans gabarit, le champ est omis").isTrue();
    }

    @Et("la version {int} de {string} est marquée à confirmer par l'organisme")
    public void aConfirmer(int version, String code) throws Exception {
        JsonNode importe = corps();
        assertThat(importe.get("code").asString()).isEqualTo(code);
        assertThat(importe.get("version").asInt()).isEqualTo(version);
        assertThat(importe.get("aConfirmer").asBoolean()).isTrue();
        assertThat(importe.get("source").asString()).contains("à confirmer par l'organisme");
    }

    @Et("le plan relu suit {string} version {int}, avec le constat {int}")
    public void planRelu(String code, int version, int numero) throws Exception {
        JsonNode lu = lire(comme(get("/api/plans-d-intervention/usagers/" + usager + "/" + plan),
                "ROLE_TS_INTERVENANT"));
        assertThat(lu.get("gabarit").get("code").asString()).isEqualTo(code);
        assertThat(lu.get("gabarit").get("version").asInt()).isEqualTo(version);
        assertThat(lu.get("courante").get("inscriptions").get(0).get("numero").asInt()).isEqualTo(numero);
    }

    @Et("le refus du gabarit dit « {}")
    public void refus(String extrait) throws Exception {
        assertThat(corps().get("detail").asString()).contains("« " + extrait);
    }

    private void ouvrir(Map<String, Object> inscription) throws Exception {
        usager = lire(comme(post("/api/registre-usagers"), "ROLE_TS_INSCRIPTION").content(JSON.writeValueAsString(
                Map.of("nam", nam(), "nom", "Gagnon", "prenom", "Paul", "dateDeNaissance", "1940-01-01",
                        "telephone", "418-555-0148")))).get("identifiant").asString();
        executer(comme(post("/api/plans-d-intervention/usagers/" + usager), "ROLE_TS_INTERVENANT").content(
                JSON.writeValueAsString(Map.of("type", pti(), "titre", "PTI de M. Gagnon", "contenu", Map.of(
                        "enVigueurLe", LocalDate.now().toString(), "elements", List.of(),
                        "inscriptions", List.of(inscription))))));
        if (reponse.getStatus() == 201) {
            plan = corps().get("identifiant").asString();
        }
    }

    private String pti() throws Exception {
        for (JsonNode type : lire(comme(get("/api/plans-d-intervention/types"), "ROLE_TS_INTERVENANT"))) {
            if (type.get("libelle").asString().startsWith("Plan thérapeutique infirmier")) {
                return type.get("identifiant").asString();
            }
        }
        throw new AssertionError("type PTI absent");
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode corps() throws Exception {
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        MockHttpServletResponse lue = mvc.perform(requete).andReturn().getResponse();
        assertThat(lue.getStatus()).as("lecture préparatoire").isBetween(200, 299);
        return JSON.readTree(lue.getContentAsString(StandardCharsets.UTF_8));
    }

    private MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", ici.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    /** Un NAM valide et propre au scénario : la base refuse deux usagers au même NAM. */
    private static String nam() {
        String debut = "BDDG%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
