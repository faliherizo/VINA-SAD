package ca.vinaitsolution.telesoin.persistance;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * DYN-02 (DYN-SA-04, DYN-SA-05) — réglages validés par schéma et catalogue enrichi, sur la vraie
 * base, à travers HTTP.
 */
@AutoConfigureMockMvc
@DisplayName("Configuration des modules sur PostgreSQL (DYN-02)")
class ConfigurationDesModulesSurPostgresTest extends SurPostgresReel {

    private static final String SUPER_ADMIN = "ROLE_TS_SUPER_ADMIN";

    @Autowired private MockMvc mvc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "essai")
                .header("X-Telesoin-Etablissement", IdentifiantEtablissement.capitaleNationale().code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static String chemin(IdentifiantEtablissement etablissement) {
        return "/api/exploitation/etablissements/" + etablissement.code() + "/modules/ia-assistance/configuration";
    }

    @Test
    @DisplayName("lit le défaut, enregistre une valeur valide, refuse une valeur hors schéma sans l'écrire")
    void reglages() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();

        mvc.perform(en(get(chemin(etablissement)), SUPER_ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valeurs.moteur").value("local"))
                .andExpect(jsonPath("$.champs[0].cle").value("moteur"))
                .andExpect(jsonPath("$.champs[0].type").value("string"))
                .andExpect(jsonPath("$.champs[0].choix[0]").value("local"));

        mvc.perform(en(put(chemin(etablissement)), SUPER_ADMIN).content("{\"valeurs\":{\"moteur\":\" local \"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valeurs.moteur").value("local"));

        mvc.perform(en(put(chemin(etablissement)), SUPER_ADMIN).content("{\"valeurs\":{\"moteur\":\"distant\"}}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("[local]")));
        mvc.perform(en(put(chemin(etablissement)), SUPER_ADMIN).content("{\"valeurs\":{\"couleur\":\"bleu\"}}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(get(chemin(etablissement)), SUPER_ADMIN))
                .andExpect(jsonPath("$.valeurs.moteur").value("local"));

        mvc.perform(en(get(chemin(etablissement)), "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/exploitation/etablissements/" + etablissement.code()
                        + "/modules/inconnu/configuration"), SUPER_ADMIN))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("le catalogue montre permissions, référentiels et réglages de chaque module")
    void catalogue() throws Exception {
        mvc.perform(en(get("/api/exploitation/modules"), SUPER_ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.cle == 'telesurveillance')].permissions[*]",
                        hasItem("telesurveillance.alertes.traiter")))
                .andExpect(jsonPath("$[?(@.cle == 'dossier-sante')].referentiels[*]", hasItem("type-d-intervention")))
                .andExpect(jsonPath("$[?(@.cle == 'ia-assistance')].reglages[*].cle", hasItem("moteur")));
    }
}
