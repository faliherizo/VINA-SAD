package ca.vinaitsolution.telesoin.persistance;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * DYN-07, FONC-T05 — un formulaire conçu sans programmation, destiné à l'intervenant, rempli au sujet
 * d'un usager et relu avec sa version, de bout en bout sur la vraie base et à travers HTTP.
 */
@AutoConfigureMockMvc
@DisplayName("Formulaires de l'intervenant sur PostgreSQL (DYN-07)")
class FormulairesSurPostgresTest extends SurPostgresReel {

    @Autowired private MockMvc mvc;
    @Autowired private DepotUsagers usagers;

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
                SourceUsager.SAISIE_MANUELLE, Instant.now(), "adm", Instant.now()));
        return id.valeur();
    }

    @Test
    @DisplayName("conçu, tiré d'un référentiel, destiné, publié, rempli puis relu; jamais ailleurs ni par l'usager")
    void deBoutEnBout() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        String pilote = "ROLE_TS_PILOTAGE";
        mvc.perform(en(post("/api/questionnaires"), etablissement, pilote)
                .content("{\"code\":\"EVAL-CONTACT\",\"titre\":\"Évaluation du contact\"}"))
                .andExpect(status().isCreated());
        mvc.perform(en(get("/api/questionnaires/referentiels"), etablissement, pilote))
                .andExpect(jsonPath("$[*].type", hasItem("type-d-intervention")))
                // Le pilote lit le nom du référentiel, non sa clé.
                .andExpect(jsonPath("$[?(@.type == 'type-d-intervention')].libelle", hasItem("Types d'intervention")));
        mvc.perform(en(post("/api/questionnaires/EVAL-CONTACT/champs-referentiel"), etablissement, pilote)
                .content("""
                        {"codeQuestion":"MODALITE","libelle":"Modalité du contact",
                         "typeDeReferentiel":"type-d-intervention","obligatoire":true}"""))
                .andExpect(status().isCreated());
        mvc.perform(en(put("/api/questionnaires/EVAL-CONTACT/destination"), etablissement, pilote)
                .content("{\"destination\":\"INTERVENANT\"}"))
                .andExpect(status().isNoContent());
        mvc.perform(en(get("/api/questionnaires/EVAL-CONTACT"), etablissement, pilote))
                .andExpect(jsonPath("$.destination").value("INTERVENANT"))
                .andExpect(jsonPath("$.questions[0].type").value("CHOIX_UNIQUE"));
        mvc.perform(en(post("/api/questionnaires/EVAL-CONTACT/publication"), etablissement, pilote))
                .andExpect(status().isCreated());
        mvc.perform(en(get("/api/questionnaires/EVAL-CONTACT/versions"), etablissement, pilote))
                .andExpect(jsonPath("$[0].destination").value("INTERVENANT"));

        String intervenant = "ROLE_TS_INTERVENANT";
        mvc.perform(en(get("/api/formulaires"), etablissement, intervenant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItem("EVAL-CONTACT")))
                .andExpect(jsonPath("$[?(@.code == 'EVAL-CONTACT')].questions[0].choix[0].code",
                        hasItem("APPEL_TELEPHONIQUE")));
        mvc.perform(en(get("/api/formulaires"), nouvelEtablissement(), intervenant))
                .andExpect(jsonPath("$[*].code", not(hasItem("EVAL-CONTACT"))));

        UUID usager = usager(etablissement);
        String adresse = "/api/formulaires/EVAL-CONTACT/usagers/" + usager;
        mvc.perform(en(post(adresse), etablissement, intervenant).content("{\"reponses\":{\"MODALITE\":\"VISITE\"}}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(post(adresse), etablissement, intervenant).content("{\"reponses\":{\"MODALITE\":\"ENSEIGNEMENT\"}}"))
                .andExpect(status().isCreated());
        mvc.perform(en(post(adresse), etablissement, intervenant).content("{}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(post(adresse), etablissement, pilote).content("{\"reponses\":{\"MODALITE\":\"ENSEIGNEMENT\"}}"))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/formulaires/usagers/" + usager + "/fiches"), etablissement, intervenant))
                .andExpect(jsonPath("$[0].titre").value("Évaluation du contact"))
                .andExpect(jsonPath("$[0].numeroVersion").value(1))
                .andExpect(jsonPath("$[0].reponses.MODALITE").value("ENSEIGNEMENT"));
        mvc.perform(en(get("/api/formulaires/usagers/" + usager + "/fiches"), nouvelEtablissement(), intervenant))
                .andExpect(status().isNotFound());
    }
}
