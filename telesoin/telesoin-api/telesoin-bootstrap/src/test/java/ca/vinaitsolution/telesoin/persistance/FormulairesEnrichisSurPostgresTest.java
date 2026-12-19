package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Lot A3 (critères 4.3, 4.4, 4.5, 4.9 et 4.10 du Devis, ADR-0032) de bout en bout sur la vraie base et à
 * travers HTTP : structure enrichie, applicabilité, essai sans écriture, publication, saisie progressive
 * préremplie, finalisation revalidée, retrait daté, et les verrous posés par la migration 079.
 */
@AutoConfigureMockMvc
@DisplayName("Formulaires enrichis sur PostgreSQL (lot A3)")
class FormulairesEnrichisSurPostgresTest extends SurPostgresReel {

    private static final String PILOTE = "ROLE_TS_PILOTAGE";
    private static final String INTERVENANT = "ROLE_TS_INTERVENANT";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired private MockMvc mvc;
    @Autowired private DepotUsagers usagers;
    @Autowired private JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "inf.tremblay")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private UUID usager(IdentifiantEtablissement etablissement) {
        IdentifiantUsager id = new IdentifiantUsager(UUID.randomUUID());
        usagers.enregistrer(Usager.reconstituer(id, etablissement,
                new Usager.Identite(new NumeroAssuranceMaladie("LAVJ50010111"), "Lavoie", "Jean",
                        LocalDate.of(1950, 1, 1), null, null),
                SourceUsager.SAISIE_MANUELLE, Instant.parse("2026-01-01T00:00:00Z"), "adm", null));
        return id.valeur();
    }

    private void concevoir(IdentifiantEtablissement ici) throws Exception {
        mvc.perform(en(post("/api/questionnaires"), ici, PILOTE)
                .content("{\"code\":\"EVAL-A3\",\"titre\":\"Évaluation enrichie\"}"))
                .andExpect(status().isCreated());
        mvc.perform(en(put("/api/questionnaires/EVAL-A3/destination"), ici, PILOTE)
                .content("{\"destination\":\"INTERVENANT\"}")).andExpect(status().isNoContent());
        mvc.perform(en(put("/api/questionnaires/EVAL-A3"), ici, PILOTE).content("""
                {"titre":"Évaluation enrichie","questions":[
                  {"code":"NAISSANCE","libelle":"Date de naissance","type":"DATE","obligatoire":true,
                   "section":"IDENTITE","source":"USAGER.DATE_DE_NAISSANCE"},
                  {"code":"AGE","libelle":"Âge","type":"CALCUL","obligatoire":false,"section":"IDENTITE",
                   "calcul":"annees(NAISSANCE, aujourdhui())"},
                  {"code":"SIEGE","libelle":"Siège","type":"TEXTE","obligatoire":true,"section":"PLAIES"},
                  {"code":"SURFACE","libelle":"Surface","type":"NUMERIQUE","obligatoire":false,"section":"PLAIES"},
                  {"code":"SYMPTOMES","libelle":"Symptômes","type":"CHOIX_MULTIPLE","obligatoire":false,
                   "choix":[{"code":"TOUX","libelle":"Toux"},{"code":"FIEVRE","libelle":"Fièvre"}]},
                  {"code":"PRECISION","libelle":"Précision","type":"TEXTE","obligatoire":true,
                   "afficherSi":"contient(SYMPTOMES, 'FIEVRE')"}]}"""))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("structure, cible, essaie sans écrire, publie, puis se remplit progressivement et se finalise")
    void deBoutEnBout() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        concevoir(ici);

        mvc.perform(en(post("/api/questionnaires/EVAL-A3/essai"), ici, PILOTE).content("{\"reponses\":{}}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(put("/api/questionnaires/EVAL-A3/structure"), ici, PILOTE).content("""
                {"sections":[{"code":"IDENTITE","libelle":"Identité","repetable":false,"maximum":1},
                             {"code":"PLAIES","libelle":"Plaies","repetable":true,"maximum":3}],
                 "validations":[{"code":"SURFACE-BORNEE","expression":"somme(SURFACE) <= 30",
                                 "message":"La surface totale ne dépasse pas 30 cm² : corrigez une surface.",
                                 "codeQuestion":"SURFACE"}]}"""))
                .andExpect(status().isNoContent());
        mvc.perform(en(get("/api/questionnaires/sources-de-preremplissage"), ici, INTERVENANT))
                .andExpect(jsonPath("$[*].code", hasItem("SANTE.ALLERGIES")))
                .andExpect(jsonPath("$[*].code", hasItem("MESURE.POIDS")));
        mvc.perform(en(get("/api/questionnaires/applicabilite/dimensions"), ici, PILOTE))
                .andExpect(jsonPath("$.contextes[*].code", hasItem("DOMICILE")))
                // Le rôle se lit par le libellé de l'établissement, rattaché au rôle codé que la règle nomme.
                .andExpect(jsonPath("$.roles[?(@.code == 'ROLE_TS_INTERVENANT')].libelle", hasItem("Intervenant")));
        mvc.perform(en(put("/api/questionnaires/EVAL-A3/applicabilite"), ici, PILOTE)
                .content("{\"contextes\":[\"DOMICILE\"]}")).andExpect(status().isNoContent());
        mvc.perform(en(put("/api/questionnaires/EVAL-A3/applicabilite"), ici, PILOTE)
                .content("{\"contextes\":[\"LUNE\"]}")).andExpect(status().isUnprocessableEntity());
        mvc.perform(en(get("/api/questionnaires/EVAL-A3"), ici, PILOTE))
                .andExpect(jsonPath("$.sections[1].repetable").value(true))
                .andExpect(jsonPath("$.validations[0].code").value("SURFACE-BORNEE"))
                .andExpect(jsonPath("$.applicabilite.contextes[0]").value("DOMICILE"))
                .andExpect(jsonPath("$.questions[1].calcul").value("annees(NAISSANCE, aujourdhui())"));

        mvc.perform(en(post("/api/questionnaires/EVAL-A3/essai"), ici, PILOTE).content("""
                {"reponses":{"NAISSANCE":"1950-01-01","SIEGE[1]":"Talon","SURFACE[1]":"25","SURFACE[2]":"10",
                             "SYMPTOMES":"FIEVRE"}}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.formulaire.code").value("EVAL-A3"))
                .andExpect(jsonPath("$.occurrences.PLAIES").value(2))
                .andExpect(jsonPath("$.anomalies[*].code", hasItem("SURFACE-BORNEE")))
                .andExpect(jsonPath("$.anomalies[*].cle", hasItem("SIEGE[2]")))
                .andExpect(jsonPath("$.anomalies[*].cle", hasItem("PRECISION")));
        mvc.perform(en(get("/api/questionnaires/EVAL-A3/versions"), ici, PILOTE))
                .andExpect(jsonPath("$.length()").value(0));

        mvc.perform(en(post("/api/questionnaires/EVAL-A3/publication"), ici, PILOTE)).andExpect(status().isCreated());
        UUID usager = usager(ici);
        String base = "/api/formulaires/usagers/" + usager;
        mvc.perform(en(get(base + "/applicables"), ici, INTERVENANT))
                .andExpect(jsonPath("$[*].code", not(hasItem("EVAL-A3"))));
        mvc.perform(en(get(base + "/applicables").param("contexte", "DOMICILE"), ici, INTERVENANT))
                .andExpect(jsonPath("$[*].code", hasItem("EVAL-A3")))
                .andExpect(jsonPath("$[?(@.code == 'EVAL-A3')].sections[1].code", hasItem("PLAIES")));

        String ouverte = mvc.perform(en(post("/api/formulaires/EVAL-A3/usagers/" + usager + "/saisies"), ici,
                        INTERVENANT).content("{\"contexte\":\"DOMICILE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.reponses.NAISSANCE").value("1950-01-01"))
                .andExpect(jsonPath("$.origines.NAISSANCE.source").value("USAGER.DATE_DE_NAISSANCE"))
                .andExpect(jsonPath("$.statut").value("EN_COURS"))
                .andReturn().getResponse().getContentAsString();
        String saisie = JSON.readTree(ouverte).get("identifiant").asString();
        mvc.perform(en(put(base + "/saisies/" + saisie), ici, INTERVENANT).content("""
                {"reponses":{"NAISSANCE":"1950-01-01","SIEGE[1]":"Talon","SURFACE[1]":"12","SYMPTOMES":"TOUX"}}"""))
                .andExpect(status().isOk()).andExpect(jsonPath("$.modifieeA").exists());
        mvc.perform(en(get(base + "/saisies"), ici, INTERVENANT))
                .andExpect(jsonPath("$[0].nombreDeReponses").value(4));
        mvc.perform(get(base + "/saisies/" + saisie).header("X-Telesoin-Utilisateur", "autre.intervenante")
                        .header("X-Telesoin-Etablissement", ici.code()).header("X-Telesoin-Roles", INTERVENANT))
                .andExpect(status().isForbidden());
        mvc.perform(en(get(base + "/saisies/" + saisie), ici, INTERVENANT))
                .andExpect(jsonPath("$.reponses['SIEGE[1]']").value("Talon"))
                .andExpect(jsonPath("$.aujourdhui").exists());
        mvc.perform(en(post(base + "/saisies/" + saisie + "/finalisation"), ici, INTERVENANT)
                        .content("{\"reponses\":{\"NAISSANCE\":\"1950-01-01\",\"SYMPTOMES\":\"FIEVRE\"}}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("PRECISION")));
        mvc.perform(en(post(base + "/saisies/" + saisie + "/finalisation"), ici, INTERVENANT).content("""
                {"reponses":{"NAISSANCE":"1950-01-01","SIEGE[1]":"Talon","SURFACE[1]":"12","SYMPTOMES":"TOUX",
                             "AGE":"999"}}"""))
                .andExpect(status().isCreated());
        mvc.perform(en(get(base + "/fiches"), ici, INTERVENANT))
                .andExpect(jsonPath("$[0].reponses.AGE").value(String.valueOf(
                        java.time.Period.between(LocalDate.of(1950, 1, 1), LocalDate.now(java.time.ZoneId.of("America/Toronto"))).getYears())))
                .andExpect(jsonPath("$[0].reponses['SURFACE[1]']").value("12"));
        mvc.perform(en(get(base + "/provenances"), ici, INTERVENANT))
                .andExpect(jsonPath("$.*.NAISSANCE.source", hasItem("USAGER.DATE_DE_NAISSANCE")));
        mvc.perform(en(put(base + "/saisies/" + saisie), ici, INTERVENANT).content("{\"reponses\":{}}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(get(base + "/saisies"), ici, INTERVENANT)).andExpect(jsonPath("$.length()").value(0));

        // Verrou de la base : une saisie close ne se réécrit pas, ne se supprime pas.
        assertThatThrownBy(() -> jdbc.update("update formulaire_saisie set reponses = '{}' where identifiant = ?::uuid",
                saisie)).hasMessageContaining("ne se modifie plus");
        assertThatThrownBy(() -> jdbc.update("delete from formulaire_saisie where identifiant = ?::uuid", saisie))
                .hasMessageContaining("ne se supprime pas");
    }

    @Test
    @DisplayName("une saisie s'abandonne; la version retirée ne s'offre plus, ses fiches restent lisibles")
    void abandonEtRetrait() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        concevoir(ici);
        mvc.perform(en(put("/api/questionnaires/EVAL-A3/structure"), ici, PILOTE).content("""
                {"sections":[{"code":"IDENTITE","libelle":"Identité","repetable":false,"maximum":1},
                             {"code":"PLAIES","libelle":"Plaies","repetable":true,"maximum":3}],"validations":[]}"""))
                .andExpect(status().isNoContent());
        mvc.perform(en(post("/api/questionnaires/EVAL-A3/publication"), ici, PILOTE)).andExpect(status().isCreated());
        UUID usager = usager(ici);
        String base = "/api/formulaires/usagers/" + usager;
        mvc.perform(en(post("/api/formulaires/EVAL-A3/usagers/" + usager), ici, INTERVENANT).content("""
                {"reponses":{"NAISSANCE":"1950-01-01","SIEGE[1]":"Talon"}}"""))
                .andExpect(status().isCreated());
        String ouverte = mvc.perform(en(post("/api/formulaires/EVAL-A3/usagers/" + usager + "/saisies"), ici,
                        INTERVENANT).content("{}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String saisie = JSON.readTree(ouverte).get("identifiant").asString();
        mvc.perform(en(delete(base + "/saisies/" + saisie), ici, INTERVENANT)).andExpect(status().isNoContent());

        mvc.perform(en(post("/api/questionnaires/EVAL-A3/versions/1/retrait"), ici, INTERVENANT)
                .content("{\"motif\":\"Remplacée\"}")).andExpect(status().isForbidden());
        mvc.perform(en(post("/api/questionnaires/EVAL-A3/versions/1/retrait"), ici, PILOTE)
                .content("{\"motif\":\" \"}")).andExpect(status().isBadRequest());
        mvc.perform(en(post("/api/questionnaires/EVAL-A3/versions/1/retrait"), ici, PILOTE)
                        .content("{\"motif\":\"Remplacée par l'échelle validée\"}"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.numeroVersion").value(1));
        mvc.perform(en(post("/api/questionnaires/EVAL-A3/versions/1/retrait"), ici, PILOTE)
                .content("{\"motif\":\"Encore\"}")).andExpect(status().isUnprocessableEntity());
        mvc.perform(en(get("/api/questionnaires/EVAL-A3/retraits"), ici, PILOTE))
                .andExpect(jsonPath("$[0].motif").value("Remplacée par l'échelle validée"));

        mvc.perform(en(get("/api/formulaires"), ici, INTERVENANT))
                .andExpect(jsonPath("$[*].code", not(hasItem("EVAL-A3"))));
        mvc.perform(en(post("/api/formulaires/EVAL-A3/usagers/" + usager + "/saisies"), ici, INTERVENANT)
                .content("{}")).andExpect(status().isNotFound());
        mvc.perform(en(get(base + "/fiches"), ici, INTERVENANT))
                .andExpect(jsonPath("$[0].reponses.NAISSANCE").value("1950-01-01"));

        mvc.perform(en(post("/api/questionnaires/EVAL-A3/publication"), ici, PILOTE)).andExpect(status().isCreated());
        mvc.perform(en(get("/api/formulaires"), ici, INTERVENANT))
                .andExpect(jsonPath("$[*].code", hasItem("EVAL-A3")));

        assertThat(jdbc.queryForObject("select count(*) from questionnaire_retrait where etablissement = ?",
                Integer.class, ici.code())).isOne();
        assertThatThrownBy(() -> jdbc.update("update questionnaire_retrait set motif = 'x' where etablissement = ?",
                ici.code())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from questionnaire_retrait where etablissement = ?", ici.code()))
                .hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("un questionnaire de l'usager ne se publie pas avec ce que le mobile ne rend pas; l'ancien reste lu")
    void compatibiliteMobile() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        mvc.perform(en(post("/api/questionnaires"), ici, PILOTE).content("{\"code\":\"QUOTIDIEN\",\"titre\":\"Q\"}"))
                .andExpect(status().isCreated());
        mvc.perform(en(put("/api/questionnaires/QUOTIDIEN"), ici, PILOTE).content("""
                {"titre":"Q","questions":[{"code":"JOUR","libelle":"Jour","type":"DATE","obligatoire":true}]}"""))
                .andExpect(status().isNoContent());
        mvc.perform(en(post("/api/questionnaires/QUOTIDIEN/publication"), ici, PILOTE))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("application mobile")));
        mvc.perform(en(put("/api/questionnaires/QUOTIDIEN"), ici, PILOTE).content("""
                {"titre":"Q","questions":[{"code":"OK","libelle":"Ça va ?","type":"OUI_NON","obligatoire":true,
                  "afficherSi":"1 = (1"}]}"""))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail", containsString("position")));
        mvc.perform(en(get("/api/questionnaires/MPOC-SYMPTOMES/versions"), ici, PILOTE))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from questionnaire_version where enrichissement is null",
                Integer.class)).as("les versions semées restent du moteur d'origine").isPositive();
    }
}
