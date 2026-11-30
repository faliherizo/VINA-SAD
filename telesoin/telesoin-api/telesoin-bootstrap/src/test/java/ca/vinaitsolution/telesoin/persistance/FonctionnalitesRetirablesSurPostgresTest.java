package ca.vinaitsolution.telesoin.persistance;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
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
 * US-567, ADR-0167 : l'exploitation retire à un établissement une fonctionnalité dont il n'a pas besoin — la messagerie
 * avec l'usager (addenda no 1, réponse 35), un type de rapport — sans retirer le module. Le réglage est signé et
 * versionné comme tout réglage; l'API la rend introuvable, et la liste des modules offerts ne l'annonce plus.
 */
@AutoConfigureMockMvc
@DisplayName("Fonctionnalités retirables par établissement, sur PostgreSQL (US-567)")
class FonctionnalitesRetirablesSurPostgresTest extends SurPostgresReel {

    @Autowired private MockMvc mvc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete, IdentifiantEtablissement ou,
                                                    String utilisateur, String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", ou.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private void regler(IdentifiantEtablissement ou, String module, String valeurs) throws Exception {
        mvc.perform(en(put("/api/exploitation/etablissements/" + ou.code() + "/modules/" + module + "/configuration"),
                        IdentifiantEtablissement.capitaleNationale(), "exploitation", "ROLE_TS_SUPER_ADMIN")
                        .content("{\"valeurs\":" + valeurs + "}"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("offertes par défaut; retirées, elles sont introuvables pour cet établissement seulement")
    void retraitParLExploitation() throws Exception {
        IdentifiantEtablissement ou = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();

        mvc.perform(en(get("/api/navigation/modules"), ou, "louise", "ROLE_TS_USAGER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItem("communication.messagerieUsager")))
                .andExpect(jsonPath("$", hasItem("rapports.utilisation")));
        mvc.perform(en(get("/api/communication/mes-conversations"), ou, "louise", "ROLE_TS_USAGER"))
                .andExpect(status().isOk());

        regler(ou, "communication", "{\"fonctionnaliteMessagerieUsager\":\"false\"}");
        regler(ou, "rapports", "{\"fonctionnaliteUtilisation\":\"false\"}");

        mvc.perform(en(get("/api/navigation/modules"), ou, "louise", "ROLE_TS_USAGER"))
                .andExpect(jsonPath("$", hasItem("communication")))
                .andExpect(jsonPath("$", not(hasItem("communication.messagerieUsager"))))
                .andExpect(jsonPath("$", not(hasItem("rapports.utilisation"))));
        mvc.perform(en(get("/api/communication/mes-conversations"), ou, "louise", "ROLE_TS_USAGER"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("erreur.fonctionnalite-indisponible"))
                .andExpect(jsonPath("$.fonctionnalite").value("communication.messagerieUsager"))
                .andExpect(jsonPath("$.module").value("communication"));
        mvc.perform(en(get("/api/communication/mes-conversations"), ou, "inf.tremblay", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk());
        mvc.perform(en(get("/api/rapports"), ou, "pilote", "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", not(hasItem("utilisation"))))
                .andExpect(jsonPath("$[*].code", hasItem("activite_clinique")));
        mvc.perform(en(get("/api/rapports/utilisation"), ou, "pilote", "ROLE_TS_PILOTAGE"))
                .andExpect(status().isNotFound());

        mvc.perform(en(get("/api/communication/mes-conversations"), voisin, "roger", "ROLE_TS_USAGER"))
                .andExpect(status().isOk());
        mvc.perform(en(get("/api/rapports"), voisin, "pilote", "ROLE_TS_PILOTAGE"))
                .andExpect(jsonPath("$[*].code", hasItem("utilisation")));

        regler(ou, "communication", "{\"fonctionnaliteMessagerieUsager\":\"true\"}");
        mvc.perform(en(get("/api/communication/mes-conversations"), ou, "louise", "ROLE_TS_USAGER"))
                .andExpect(status().isOk());
    }
}
