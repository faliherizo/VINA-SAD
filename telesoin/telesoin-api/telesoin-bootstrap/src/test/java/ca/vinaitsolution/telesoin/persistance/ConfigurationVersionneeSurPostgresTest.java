package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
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
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotConfigurationsDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeReglages;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.dao.DataAccessException;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * FONC-T05 — rôles et réglages de modules versionnés sur la vraie base : chaque changement publie une
 * version signée, l'historique se relit par HTTP, et la base refuse de réécrire ce qui est publié.
 */
@AutoConfigureMockMvc
@DisplayName("Configuration versionnée et immuable sur PostgreSQL (FONC-T05)")
class ConfigurationVersionneeSurPostgresTest extends SurPostgresReel {

    private static final String ROLES = "/api/administration/roles";
    private static final String ADMINISTRATION = "ROLE_TS_ADMINISTRATION";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private DepotComptes comptes;
    @Autowired private DepotConfigurationsDesModules reglages;
    @Autowired private JdbcTemplate base;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "admin.essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    @Test
    @DisplayName("un rôle recomposé, restreint et attribué se relit version par version, avec ses mouvements")
    void historiqueDUnRole() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        String intervenante = "inf." + etablissement.code().toLowerCase();
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(intervenante, null, etablissement,
                "Intervenante", Set.of(Role.ROLE_TS_INTERVENANT), "empreinte", false), Instant.now()));
        String id = json.readTree(mvc.perform(en(post(ROLES), etablissement, ADMINISTRATION).content("""
                        {"code":"LIAISON","libelle":"Liaison","permissions":["referentiel.referentiels.administrer"]}"""))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString()).get("id").asText();
        mvc.perform(en(put(ROLES + "/" + id), etablissement, ADMINISTRATION).content("""
                {"libelle":"Liaison SAD","permissions":["referentiel.referentiels.administrer"]}"""))
                .andExpect(status().isOk());
        mvc.perform(en(put(ROLES + "/" + id + "/portee"), etablissement, ADMINISTRATION).content("{\"portee\":\"EQUIPE\"}"))
                .andExpect(status().isOk());
        // Chaque geste deux fois : le second est sans effet, et n'inscrit aucun mouvement.
        for (int fois = 0; fois < 2; fois++) {
            mvc.perform(en(put(ROLES + "/" + id + "/comptes/" + intervenante), etablissement, ADMINISTRATION))
                    .andExpect(status().isOk());
        }
        for (int fois = 0; fois < 2; fois++) {
            mvc.perform(en(delete(ROLES + "/" + id + "/comptes/" + intervenante), etablissement, ADMINISTRATION))
                    .andExpect(status().isOk());
        }

        mvc.perform(en(get(ROLES + "/" + id + "/historique"), etablissement, ADMINISTRATION))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("LIAISON"))
                .andExpect(jsonPath("$.versions.length()").value(3))
                .andExpect(jsonPath("$.versions[0].numero").value(3))
                .andExpect(jsonPath("$.versions[0].portee").value("EQUIPE"))
                .andExpect(jsonPath("$.versions[1].libelle").value("Liaison SAD"))
                .andExpect(jsonPath("$.versions[2].libelle").value("Liaison"))
                .andExpect(jsonPath("$.versions[2].permissions[0]").value("referentiel.referentiels.administrer"))
                .andExpect(jsonPath("$.versions[2].signePar").value("admin.essai"))
                .andExpect(jsonPath("$.mouvements.length()").value(2))
                .andExpect(jsonPath("$.mouvements[*].compte").value(org.hamcrest.Matchers.everyItem(
                        org.hamcrest.Matchers.is(intervenante))))
                .andExpect(jsonPath("$.mouvements[*].attribution").value(org.hamcrest.Matchers.containsInAnyOrder(true, false)));

        String depart = base.queryForObject("select cast(id as varchar) from role_etablissement where etablissement = ? "
                + "and code = 'ADMINISTRATION'", String.class, etablissement.code());
        mvc.perform(en(get(ROLES + "/" + depart + "/historique"), etablissement, ADMINISTRATION))
                .andExpect(jsonPath("$.versions.length()").value(1))
                .andExpect(jsonPath("$.versions[0].signePar").value(SignatureDeVersion.PLATEFORME));
        mvc.perform(en(get(ROLES + "/" + id + "/historique"), etablissement, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("des réglages changés publient une version; identiques, aucune; l'historique accompagne la lecture")
    void versionsDesReglages() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        CleDeModule module = new CleDeModule("ia-assistance");
        Instant maintenant = Instant.now().truncatedTo(ChronoUnit.MICROS);
        reglages.enregistrer(etablissement, configuration(module, "un"), new SignatureDeVersion("exploitation", maintenant));
        reglages.enregistrer(etablissement, configuration(module, "un"), new SignatureDeVersion("exploitation", maintenant));
        reglages.enregistrer(etablissement, configuration(module, "deux"), new SignatureDeVersion("autre", maintenant));

        List<VersionDeReglages> versions = reglages.versions(etablissement, module);
        assertThat(versions).extracting(VersionDeReglages::numero).containsExactly(1, 2);
        assertThat(versions.getFirst().valeurs()).containsEntry("moteur", "un").containsEntry("note", "« é,\" ».");
        assertThat(versions.getLast().signature()).isEqualTo(new SignatureDeVersion("autre", maintenant));
        assertThat(reglages.versions(nouvelEtablissement(), module)).isEmpty();

        mvc.perform(en(put("/api/exploitation/etablissements/" + etablissement.code()
                        + "/modules/ia-assistance/configuration"), etablissement, "ROLE_TS_SUPER_ADMIN")
                        .content("{\"valeurs\":{\"moteur\":\"local\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.historique[0].numero").value(3))
                .andExpect(jsonPath("$.historique[0].valeurs.moteur").value("local"))
                .andExpect(jsonPath("$.historique[0].signePar").value("admin.essai"));
    }

    @Test
    @DisplayName("la base refuse de modifier, supprimer ou tronquer une version publiée ou un mouvement")
    void immuable() throws Exception {
        IdentifiantEtablissement etablissement = nouvelEtablissement();
        mvc.perform(en(get(ROLES), etablissement, ADMINISTRATION)).andExpect(status().isOk());
        reglages.enregistrer(etablissement, configuration(new CleDeModule("ia-assistance"), "un"),
                SignatureDeVersion.plateforme(Instant.now()));
        String role = base.queryForObject("select cast(role_id as varchar) from role_version where etablissement = ? "
                + "limit 1", String.class, etablissement.code());
        base.update("insert into attribution_role_mouvement (id, etablissement, role_id, compte, attribution, signe_par, "
                + "signe_a) values (gen_random_uuid(), ?, cast(? as uuid), 'c', true, 'admin', now())",
                etablissement.code(), role);

        for (String table : List.of("role_version", "attribution_role_mouvement", "reglage_module_version")) {
            assertThatThrownBy(() -> base.update("update " + table + " set signe_par = 'faussaire' where etablissement = ?",
                    etablissement.code())).as(table).isInstanceOf(DataAccessException.class)
                    .hasMessageContaining("immuable");
            assertThatThrownBy(() -> base.update("delete from " + table + " where etablissement = ?",
                    etablissement.code())).as(table).isInstanceOf(DataAccessException.class)
                    .hasMessageContaining("immuable");
            assertThatThrownBy(() -> base.execute("truncate " + table + " cascade")).as(table)
                    .isInstanceOf(DataAccessException.class).hasMessageContaining("immuable");
            assertThat(base.queryForObject("select count(*) from " + table + " where etablissement = ?", Integer.class,
                    etablissement.code())).as(table).isPositive();
        }
    }

    private static ConfigurationDeModule configuration(CleDeModule module, String moteur) {
        TreeMap<String, String> valeurs = new TreeMap<>();
        valeurs.put("moteur", moteur);
        valeurs.put("note", "« é,\" ».");
        return new ConfigurationDeModule(module, valeurs);
    }
}
