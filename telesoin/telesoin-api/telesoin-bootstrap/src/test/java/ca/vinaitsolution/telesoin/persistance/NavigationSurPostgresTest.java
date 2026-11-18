package ca.vinaitsolution.telesoin.persistance;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-105 (DYN-09, FONC-T06) — le menu suit les modules actifs, sur la vraie base, à travers HTTP.
 *
 * <p>Ce qui est prouvé : désactiver un module retire ses écrans du web <em>et</em> du mobile, pour
 * cet établissement seulement, et les rôles filtrent comme la sécurité des adresses.
 */
@AutoConfigureMockMvc
@DisplayName("Navigation calculée par le serveur sur PostgreSQL (US-105)")
class NavigationSurPostgresTest extends SurPostgresReel {

    @Autowired private MockMvc mvc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement,
                                                   String roles) {
        return requete.header("X-Telesoin-Utilisateur", "essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles);
    }

    private void desactiver(IdentifiantEtablissement etablissement, String module) throws Exception {
        mvc.perform(en(post("/api/exploitation/etablissements/" + etablissement.code() + "/modules/"
                        + module + "/desactivation"),
                        IdentifiantEtablissement.capitaleNationale(), "ROLE_TS_SUPER_ADMIN"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("désactiver un module retire ses écrans, web et mobile, pour cet établissement seul")
    void moduleDesactive() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();

        mvc.perform(en(get("/api/navigation"), concerne, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].chemin", hasItems("/journal", "/rapports", "/questionnaires")))
                .andExpect(jsonPath("$[*].chemin", not(hasItem("/exploitation"))));

        // Les rapports ne sont requis par aucun module : on peut les retirer seuls.
        desactiver(concerne, "rapports");
        // L'assistance IA requiert le contenu éducatif : on la retire d'abord.
        desactiver(concerne, "ia-assistance");
        desactiver(concerne, "education");

        mvc.perform(en(get("/api/navigation"), concerne, "ROLE_TS_PILOTAGE"))
                .andExpect(jsonPath("$[*].chemin", not(hasItem("/rapports"))))
                .andExpect(jsonPath("$[*].chemin", hasItem("/journal")));
        mvc.perform(en(get("/api/navigation").param("surface", "MOBILE"), concerne, "ROLE_TS_USAGER"))
                .andExpect(jsonPath("$[*].chemin", not(hasItem("fiches"))))
                .andExpect(jsonPath("$[*].chemin", hasItems("compte", "messages")));

        mvc.perform(en(get("/api/navigation"), voisin, "ROLE_TS_PILOTAGE"))
                .andExpect(jsonPath("$[*].chemin", hasItem("/rapports")));
        mvc.perform(en(get("/api/navigation").param("surface", "MOBILE"), voisin, "ROLE_TS_USAGER"))
                .andExpect(jsonPath("$[*].chemin", hasItem("fiches")));
    }

    @Test
    @DisplayName("FONC-T06 — les modules offerts suivent l'établissement, sans écran : l'assistance IA comprise")
    void modulesOfferts() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();

        mvc.perform(en(get("/api/navigation/modules"), concerne, "ROLE_TS_USAGER"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasItems("plateforme", "communication", "ia-assistance")));

        // L'assistance IA n'a aucun écran : la navigation ne pouvait pas dire qu'elle s'éteint.
        desactiver(concerne, "ia-assistance");

        mvc.perform(en(get("/api/navigation/modules"), concerne, "ROLE_TS_USAGER"))
                .andExpect(jsonPath("$", not(hasItem("ia-assistance"))))
                .andExpect(jsonPath("$", hasItems("plateforme", "communication")));
        mvc.perform(en(get("/api/navigation/modules"), voisin, "ROLE_TS_USAGER"))
                .andExpect(jsonPath("$", hasItem("ia-assistance")));
        mvc.perform(get("/api/navigation/modules"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("les rôles filtrent; une surface inconnue est refusée; l'anonyme n'obtient rien")
    void rolesEtRefus() throws Exception {
        IdentifiantEtablissement exploitation = IdentifiantEtablissement.capitaleNationale();
        mvc.perform(en(get("/api/navigation"), exploitation, "ROLE_TS_SUPER_ADMIN"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].chemin", hasItems("/exploitation", "/exploitation/modules")))
                .andExpect(jsonPath("$[*].chemin", not(hasItem("/cohorte"))));
        mvc.perform(en(get("/api/navigation").param("surface", "MONTRE"), exploitation, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/navigation"))
                .andExpect(status().isUnauthorized());
    }
}
