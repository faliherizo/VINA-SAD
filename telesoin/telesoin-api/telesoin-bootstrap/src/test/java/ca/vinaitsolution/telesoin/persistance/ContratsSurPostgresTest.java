package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * DYN-01 (DYN-SA-01, DYN-SA-02, DYN-SA-08) — cycle de vie, contrat et plafond de licences sur la
 * vraie base, à travers HTTP.
 */
@AutoConfigureMockMvc
@DisplayName("Cycle de vie et contrat des établissements sur PostgreSQL (DYN-01)")
class ContratsSurPostgresTest extends SurPostgresReel {

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate base;

    private static MockHttpServletRequestBuilder exploitation(MockHttpServletRequestBuilder requete) {
        return requete.header("X-Telesoin-Utilisateur", "exploitation")
                .header("X-Telesoin-Etablissement", IdentifiantEtablissement.capitaleNationale().code())
                .header("X-Telesoin-Roles", "ROLE_TS_SUPER_ADMIN")
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static String contrat(String plafond, String region) {
        return """
                {"lot":"Lot 1","debut":"2027-04-01","fin":"2031-03-31","optionsPrevues":1,
                 "plafondDeLicences":%s,"seuilDAlerte":90,"regionDHebergement":"%s"}""".formatted(plafond, region);
    }

    @Test
    @DisplayName("la migration a converti « actif » en état; l'inscription en préparation se met en service puis se clôture")
    void cycleDeVie() throws Exception {
        assertThat(base.queryForObject("select etat from etablissement where code = 'SQ-CN'", String.class))
                .isEqualTo("ACTIF");
        String code = "T-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        mvc.perform(exploitation(post("/api/exploitation/etablissements"))
                        .content("{\"code\":\"" + code + "\",\"nom\":\"Préparé\",\"enPreparation\":true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.etat").value("EN_PREPARATION"))
                .andExpect(jsonPath("$.actif").value(false));
        mvc.perform(exploitation(post("/api/exploitation/etablissements/" + code + "/mise-en-service")))
                .andExpect(status().isNoContent());
        mvc.perform(exploitation(post("/api/exploitation/etablissements/" + code + "/cloture")))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(exploitation(post("/api/exploitation/etablissements/" + code + "/engagement-de-cloture")))
                .andExpect(status().isNoContent());
        // FONC-S05 : la clôture définitive attend la remise du paquet de fin de contrat.
        mvc.perform(exploitation(post("/api/exploitation/etablissements/" + code + "/cloture")))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(exploitation(get("/api/exploitation/etablissements/" + code + "/fin-de-contrat/paquet")))
                .andExpect(status().isOk());
        String paquet = base.queryForObject(
                "select id from paquet_de_donnees where etablissement = ? order by produit_a desc limit 1",
                String.class, code);
        mvc.perform(exploitation(post("/api/exploitation/etablissements/" + code + "/fin-de-contrat/remise"))
                        .content("{\"paquet\":\"" + paquet + "\",\"moyen\":\"Dépôt sécurisé\"}"))
                .andExpect(status().isOk());
        mvc.perform(exploitation(post("/api/exploitation/etablissements/" + code + "/cloture")))
                .andExpect(status().isNoContent());
        mvc.perform(exploitation(get("/api/exploitation/etablissements")))
                .andExpect(jsonPath("$[?(@.code == '" + code + "')].etat").value("CLOTURE"));
        mvc.perform(exploitation(post("/api/exploitation/etablissements/" + code + "/reactivation")))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    @DisplayName("contrat saisi dans une région autorisée; le plafond atteint refuse un compte de plus, relevé il l'accepte")
    void contratEtPlafond() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        String adresse = "/api/exploitation/etablissements/" + etablissement.code() + "/contrat";

        mvc.perform(exploitation(put(adresse)).content(contrat("0", "Ailleurs")))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(exploitation(put(adresse)).content(contrat("0", "Canada — Québec")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.licences.atteint").value(true));
        mvc.perform(exploitation(post(adresse + "/option")))
                .andExpect(jsonPath("$.finEffective").value("2032-03-31"));

        String compte = """
                {"identifiant":"inf.%s","nomAffichage":"Essai","roles":["ROLE_TS_INTERVENANT"],
                 "motDePasseInitial":"un-mot-de-passe-long"}""".formatted(etablissement.code().toLowerCase());
        MockHttpServletRequestBuilder creation = post("/api/administration/comptes")
                .header("X-Telesoin-Utilisateur", "admin")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", "ROLE_TS_ADMINISTRATION")
                .contentType(MediaType.APPLICATION_JSON).content(compte);
        mvc.perform(creation)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("plafond de 0 licences")));

        mvc.perform(exploitation(put(adresse)).content(contrat("5", "Canada — Québec")))
                .andExpect(jsonPath("$.optionsExercees").value(1))
                .andExpect(jsonPath("$.licences.atteint").value(false));
        mvc.perform(creation).andExpect(status().isCreated());
        mvc.perform(exploitation(get(adresse))).andExpect(jsonPath("$.licences.consommees").value(1));
    }
}
