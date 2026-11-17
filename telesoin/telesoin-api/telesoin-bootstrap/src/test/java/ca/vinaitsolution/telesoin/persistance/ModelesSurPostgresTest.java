package ca.vinaitsolution.telesoin.persistance;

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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * DYN-06 — un modèle capturé d'un établissement pilote s'applique à un autre, sur la vraie base,
 * et une seconde application ne change rien.
 */
@AutoConfigureMockMvc
@DisplayName("Modèles de paramétrage sur PostgreSQL (DYN-06)")
class ModelesSurPostgresTest extends SurPostgresReel {

    @Autowired private MockMvc mvc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder exploitation(MockHttpServletRequestBuilder requete) {
        return en(requete, IdentifiantEtablissement.capitaleNationale(), "ROLE_TS_SUPER_ADMIN");
    }

    @Test
    @DisplayName("capture le paramétrage du pilote, l'applique à la cible, puis rien de plus à la seconde application")
    void captureEtApplication() throws Exception {
        IdentifiantEtablissement pilote = nouvelEtablissement();
        IdentifiantEtablissement cible = nouvelEtablissement();
        String code = "modele-" + UUID.randomUUID().toString().substring(0, 8);
        mvc.perform(en(post("/api/administration/referentiels/type-d-intervention/valeurs"), pilote, "ROLE_TS_ADMINISTRATION")
                        .content("{\"code\":\"VISITE_CONJOINTE\",\"libelleFrancais\":\"Visite conjointe\"}"))
                .andExpect(status().isCreated());
        mvc.perform(en(post("/api/administration/roles"), pilote, "ROLE_TS_ADMINISTRATION")
                        .content("{\"code\":\"COORDINATION\",\"libelle\":\"Coordination\",\"permissions\":[\"plateforme.journal.consulter\"]}"))
                .andExpect(status().isCreated());
        mvc.perform(en(put("/api/administration/parametres/identite/motDePasseLongueurMinimale"), pilote,
                        "ROLE_TS_ADMINISTRATION").content("{\"valeur\":\"16\"}"))
                .andExpect(status().isOk());

        mvc.perform(exploitation(post("/api/exploitation/modeles-de-parametrage"))
                        .content("{\"code\":\"" + code + "\",\"libelle\":\"Est-du-Québec\",\"depuis\":\"" + pilote.code() + "\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roles[0].code").value("COORDINATION"))
                .andExpect(jsonPath("$.parametres[0].valeur").value("16"));
        mvc.perform(exploitation(get("/api/exploitation/modeles-de-parametrage")))
                .andExpect(jsonPath("$[?(@.code == '" + code + "')].valeurs[*]", org.hamcrest.Matchers.hasSize(9)));

        String application = "/api/exploitation/etablissements/" + cible.code() + "/modeles-de-parametrage/" + code
                + "/application";
        mvc.perform(exploitation(post(application)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lignes[?(@.issue == 'AJOUTE')]", org.hamcrest.Matchers.hasSize(3)));
        mvc.perform(exploitation(post(application)))
                .andExpect(jsonPath("$.lignes[?(@.issue == 'AJOUTE')]").isEmpty());
        mvc.perform(exploitation(get("/api/exploitation/etablissements/" + cible.code() + "/modeles-de-parametrage/rapports")))
                .andExpect(jsonPath("$", org.hamcrest.Matchers.hasSize(2)));

        mvc.perform(en(get("/api/administration/parametres"), cible, "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$[?(@.module == 'identite')].enVigueur.motDePasseLongueurMinimale").value("16"));
        mvc.perform(en(get("/api/exploitation/modeles-de-parametrage"), cible, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isForbidden());
    }
}
