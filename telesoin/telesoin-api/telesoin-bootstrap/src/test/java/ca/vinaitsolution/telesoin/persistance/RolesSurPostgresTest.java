package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasItems;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * DYN-04, FONC-T01 — rôles dynamiques sur la vraie base, à travers HTTP : un rôle personnalisé
 * ouvre une fonction à qui n'a pas le rôle codé, et la referme quand on le lui retire.
 */
@AutoConfigureMockMvc
@DisplayName("Rôles d'établissement sur PostgreSQL (DYN-04)")
class RolesSurPostgresTest extends SurPostgresReel {

    private static final String ROLES = "/api/administration/roles";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private DepotComptes comptes;
    @Autowired private ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles chargement;
    @Autowired private org.springframework.jdbc.core.JdbcTemplate base;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String qui, String roles) {
        return requete.header("X-Telesoin-Utilisateur", qui)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    @Test
    @DisplayName("un rôle personnalisé attribué ouvre les référentiels à une intervenante; retiré, il les referme")
    void roleSurMesure() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        String intervenante = "inf.liaison." + etablissement.code().toLowerCase();
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(intervenante, null, etablissement,
                "Infirmière de liaison", Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), Instant.now()));

        mvc.perform(en(get(ROLES), etablissement, "admin", "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].code", hasItems("ADMINISTRATION", "INTERVENANT", "PILOTAGE")))
                .andExpect(jsonPath("$[?(@.code == 'ADMINISTRATION')].permissions[*]",
                        hasItem("referentiel.referentiels.administrer")));
        mvc.perform(en(get(ROLES + "/permissions"), etablissement, "admin", "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$", hasItem("referentiel.referentiels.administrer")))
                .andExpect(jsonPath("$", org.hamcrest.Matchers.not(hasItem("plateforme.modules.gerer"))));

        String cree = mvc.perform(en(post(ROLES), etablissement, "admin", "ROLE_TS_ADMINISTRATION").content("""
                        {"code":"LIAISON","libelle":"Infirmière de liaison",
                         "permissions":["referentiel.referentiels.administrer"]}"""))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = json.readTree(cree).get("id").asText();

        mvc.perform(en(get("/api/administration/referentiels"), etablissement, intervenante, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());

        mvc.perform(en(put(ROLES + "/" + id + "/comptes/" + intervenante), etablissement, "admin", "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$.comptes[0]").value(intervenante));
        mvc.perform(en(get("/api/administration/referentiels"), etablissement, intervenante, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk());
        // La permission des référentiels n'ouvre pas l'administration des rôles.
        mvc.perform(en(get(ROLES), etablissement, intervenante, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());

        mvc.perform(en(delete(ROLES + "/" + id + "/comptes/" + intervenante), etablissement, "admin", "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$.comptes").isEmpty());
        mvc.perform(en(get("/api/administration/referentiels"), etablissement, intervenante, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("se recompose, se désactive; refuse l'auto-attribution, un rôle de départ modifié, une permission réservée")
    void reglesParHttp() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        String cree = mvc.perform(en(post(ROLES), etablissement, "admin", "ROLE_TS_ADMINISTRATION")
                        .content("{\"code\":\"STAGIAIRE\",\"libelle\":\"Stagiaire\",\"permissions\":[]}"))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        String id = json.readTree(cree).get("id").asText();

        mvc.perform(en(put(ROLES + "/" + id), etablissement, "admin", "ROLE_TS_ADMINISTRATION")
                        .content("{\"libelle\":\"Stagiaire clinique\",\"permissions\":[\"plateforme.journal.consulter\"]}"))
                .andExpect(jsonPath("$.libelle").value("Stagiaire clinique"))
                .andExpect(jsonPath("$.permissions[0]").value("plateforme.journal.consulter"));
        mvc.perform(en(post(ROLES + "/" + id + "/desactivation"), etablissement, "admin", "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$.actif").value(false));
        mvc.perform(en(post(ROLES + "/" + id + "/reactivation"), etablissement, "admin", "ROLE_TS_ADMINISTRATION"))
                .andExpect(jsonPath("$.actif").value(true));

        mvc.perform(en(put(ROLES + "/" + id + "/comptes/admin"), etablissement, "admin", "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(post(ROLES), etablissement, "admin", "ROLE_TS_ADMINISTRATION")
                        .content("{\"code\":\"EXPLOITANT\",\"libelle\":\"X\",\"permissions\":[\"plateforme.modules.gerer\"]}"))
                .andExpect(status().isUnprocessableEntity());
        String depart = json.readTree(mvc.perform(en(get(ROLES), etablissement, "admin", "ROLE_TS_ADMINISTRATION"))
                .andReturn().getResponse().getContentAsString()).get(0).get("id").asText();
        mvc.perform(en(put(ROLES + "/" + depart), etablissement, "admin", "ROLE_TS_ADMINISTRATION")
                        .content("{\"libelle\":\"X\",\"permissions\":[]}"))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(en(get("/api/utilisation/journal"), etablissement, "pilote", "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk());
        mvc.perform(en(get("/api/utilisation/journal"), etablissement, "inf", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("une permission ajoutée au modèle s'aligne une seule fois, même sous chargements simultanés")
    void alignementConcurrent() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        chargement.charger(etablissement);
        // Simule un établissement semé avant qu'une permission rejoigne le modèle de l'intervenant.
        base.update("delete from role_permission where permission = 'questionnaires.formulaires.remplir' and role_id in "
                + "(select id from role_etablissement where etablissement = ? and role_de_depart = 'ROLE_TS_INTERVENANT')",
                etablissement.code());

        java.util.concurrent.ExecutorService fils = java.util.concurrent.Executors.newFixedThreadPool(6);
        try {
            java.util.concurrent.CountDownLatch depart = new java.util.concurrent.CountDownLatch(1);
            java.util.List<java.util.concurrent.Future<?>> chargements = new java.util.ArrayList<>();
            for (int i = 0; i < 6; i++) {
                chargements.add(fils.submit(() -> {
                    depart.await();
                    return chargement.charger(etablissement);
                }));
            }
            depart.countDown();
            for (java.util.concurrent.Future<?> resultat : chargements) {
                resultat.get();
            }
        } finally {
            fils.shutdownNow();
        }
        assertThat(base.queryForObject("select count(*) from role_permission p join role_etablissement r on r.id = p.role_id "
                + "where r.etablissement = ? and r.role_de_depart = 'ROLE_TS_INTERVENANT' "
                + "and p.permission = 'questionnaires.formulaires.remplir'", Long.class, etablissement.code())).isOne();
    }
}
