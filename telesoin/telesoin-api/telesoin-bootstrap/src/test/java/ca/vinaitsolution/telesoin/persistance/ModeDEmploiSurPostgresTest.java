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
 * FONC-S10 (Contrat 10.15, 0.01.08) — le mode d'emploi suit les modules actifs, sur la vraie base,
 * à travers HTTP.
 *
 * <p>Ce qui est prouvé : désactiver un module retire la documentation de ses écrans et ses
 * parcours, web et mobile, pour cet établissement seulement — au même instant que le menu.
 */
@AutoConfigureMockMvc
@DisplayName("FONC-S10 — mode d'emploi servi par module actif, sur PostgreSQL")
class ModeDEmploiSurPostgresTest extends SurPostgresReel {

    @Autowired private MockMvc mvc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement,
                                                   String roles) {
        return requete.header("X-Telesoin-Utilisateur", "essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles);
    }

    private void desactiver(IdentifiantEtablissement etablissement, String module) throws Exception {
        mvc.perform(en(post("/api/exploitation/etablissements/" + etablissement.code()
                                + "/modules/" + module + "/desactivation"),
                        IdentifiantEtablissement.capitaleNationale(), "ROLE_TS_SUPER_ADMIN"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("désactiver un module retire sa documentation, pour cet établissement seul")
    void moduleDesactive() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();

        mvc.perform(en(get("/api/aide"), concerne, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].ecran", hasItems("/journal", "/rapports", "/protocoles")))
                .andExpect(jsonPath("$[*].ecran", not(hasItem("/exploitation"))));

        desactiver(concerne, "rapports");
        desactiver(concerne, "ia-assistance");
        desactiver(concerne, "education");

        mvc.perform(en(get("/api/aide"), concerne, "ROLE_TS_PILOTAGE"))
                .andExpect(jsonPath("$[*].ecran", not(hasItem("/rapports"))))
                .andExpect(jsonPath("$[*].ecran", hasItem("/journal")))
                .andExpect(jsonPath("$[*].titre", hasItem("Pourquoi un écran m'est-il refusé ?")));
        mvc.perform(en(get("/api/aide"), concerne, "ROLE_TS_USAGER"))
                .andExpect(jsonPath("$[*].ecran", not(hasItem("fiches"))))
                .andExpect(jsonPath("$[*].ecran", hasItems("compte", "messages", "/mon-suivi")));

        mvc.perform(en(get("/api/aide"), voisin, "ROLE_TS_PILOTAGE"))
                .andExpect(jsonPath("$[*].ecran", hasItem("/rapports")));
        mvc.perform(en(get("/api/aide"), voisin, "ROLE_TS_USAGER"))
                .andExpect(jsonPath("$[*].ecran", hasItem("fiches")));
    }

    @Test
    @DisplayName("les parcours d'un module désactivé disparaissent; les rôles filtrent les écrans")
    void parcoursEtRoles() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();

        mvc.perform(en(get("/api/aide"), concerne, "ROLE_TS_PARC"))
                .andExpect(jsonPath("$[*].ecran", hasItem("/parc")))
                .andExpect(jsonPath("$[*].ecran", not(hasItem("/protocoles"))))
                .andExpect(jsonPath("$[*].titre", hasItem("Mettre un appareil en service")));

        desactiver(concerne, "rapports");
        desactiver(concerne, "objets-connectes");

        mvc.perform(en(get("/api/aide"), concerne, "ROLE_TS_PARC"))
                .andExpect(jsonPath("$[*].ecran", not(hasItem("/parc"))))
                .andExpect(jsonPath("$[*].titre", not(hasItem("Mettre un appareil en service"))));
        mvc.perform(get("/api/aide"))
                .andExpect(status().isUnauthorized());
    }
}
