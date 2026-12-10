package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-104 — garde réelle, sur la vraie base, à travers HTTP.
 *
 * <p>Le module « contenu éducatif » sert de cobaye : il a des données propres, et seule l'assistance
 * par IA le requiert — qu'on désactive donc d'abord. Ce qui est prouvé : la fonction disparaît pour
 * l'établissement concerné seulement, ses données reviennent intactes à la réactivation, et les
 * règles de dépendance et de socle sont appliquées par l'API.
 */
@AutoConfigureMockMvc
@DisplayName("Modules des établissements sur PostgreSQL (US-104)")
class ModulesDesEtablissementsSurPostgresTest extends SurPostgresReel {

    private static final String SUPER_ADMIN = "ROLE_TS_SUPER_ADMIN";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @DisplayName("les modules offerts à l'installation sont en vigueur dès l'installation, quel que soit le fuseau")
    void modulesDOrigineDejaEnVigueur() {
        // Daté du jour UTC, un module n'était pas encore en vigueur le soir à Québec (migration 242).
        assertThat(jdbc.queryForObject("""
                select count(*) from tenant_module
                where etablissement = ? and module_cle = 'telesurveillance' and effectif_du < current_date
                """, Integer.class, IdentifiantEtablissement.capitaleNationale().code())).isEqualTo(1);
    }

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement,
                                                   String roles) {
        return requete.header("X-Telesoin-Utilisateur", "essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static String chemin(IdentifiantEtablissement etablissement, String suite) {
        return "/api/exploitation/etablissements/" + etablissement.code() + "/modules" + suite;
    }

    @Test
    @DisplayName("désactivé, le module disparaît pour cet établissement seul; réactivé, ses données reviennent")
    void desactivationSansPerte() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        IdentifiantEtablissement exploitation = IdentifiantEtablissement.capitaleNationale();
        mvc.perform(en(post("/api/education/fiches"), concerne, "ROLE_TS_PILOTAGE").content("""
                        {"code":"MPOC-RESPIRER","titre":"Bien respirer","contenu":"Inspirer lentement."}
                        """))
                .andExpect(status().isCreated());

        // L'assistance par IA, active, requiert le contenu éducatif.
        mvc.perform(en(post(chemin(concerne, "/education/desactivation")), exploitation, SUPER_ADMIN))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(post(chemin(concerne, "/ia-assistance/desactivation")), exploitation, SUPER_ADMIN))
                .andExpect(status().isNoContent());
        mvc.perform(en(post(chemin(concerne, "/education/desactivation")), exploitation, SUPER_ADMIN))
                .andExpect(status().isNoContent());

        mvc.perform(en(get("/api/education/fiches"), concerne, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("erreur.module-indisponible"))
                .andExpect(jsonPath("$.module").value("education"));
        mvc.perform(en(get("/api/education/fiches"), voisin, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk());

        mvc.perform(en(post(chemin(concerne, "/education/activation")), exploitation, SUPER_ADMIN))
                .andExpect(status().isNoContent());
        mvc.perform(en(get("/api/education/fiches"), concerne, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elements[0].code").value("MPOC-RESPIRER"));
    }

    @Test
    @DisplayName("liste l'état de chaque module; refuse dépendance inactive, module requis, socle, autre rôle")
    void reglesParHttp() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();
        IdentifiantEtablissement exploitation = IdentifiantEtablissement.capitaleNationale();

        mvc.perform(en(get(chemin(concerne, "")), exploitation, SUPER_ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.cle == 'identite')].socle").value(true))
                .andExpect(jsonPath("$[?(@.cle == 'education')].actif").value(true));

        mvc.perform(en(post(chemin(concerne, "/usager/desactivation")), exploitation, SUPER_ADMIN))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("requis par")));
        mvc.perform(en(post(chemin(concerne, "/identite/desactivation")), exploitation, SUPER_ADMIN))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(en(post(chemin(concerne, "/ia-assistance/desactivation")), exploitation, SUPER_ADMIN))
                .andExpect(status().isNoContent());
        // Rétroactif : l'assistance par IA était active après cette date.
        mvc.perform(en(post(chemin(concerne, "/education/desactivation")), exploitation, SUPER_ADMIN)
                        .content("{\"aPartirDu\":\"2001-01-01\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(post(chemin(concerne, "/education/desactivation")), exploitation, SUPER_ADMIN))
                .andExpect(status().isNoContent());
        mvc.perform(en(post(chemin(concerne, "/ia-assistance/activation")), exploitation, SUPER_ADMIN))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("« education »")));

        mvc.perform(en(get(chemin(concerne, "")), concerne, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("ADR-0204 — l'administration de l'établissement règle les siens, pour lui seul")
    void parLEtablissementLuiMeme() throws Exception {
        IdentifiantEtablissement concerne = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();
        String administration = "ROLE_TS_ADMINISTRATION";

        mvc.perform(en(get("/api/etablissement/modules"), concerne, administration))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.cle == 'identite')].socle").value(true))
                .andExpect(jsonPath("$[?(@.cle == 'education')].actif").value(true));

        mvc.perform(en(post("/api/etablissement/modules/education/desactivation"), concerne, administration))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(post("/api/etablissement/modules/ia-assistance/desactivation"), concerne, administration))
                .andExpect(status().isNoContent());
        mvc.perform(en(post("/api/etablissement/modules/education/desactivation"), concerne, administration))
                .andExpect(status().isNoContent());
        mvc.perform(en(post("/api/etablissement/modules/identite/desactivation"), concerne, administration))
                .andExpect(status().isUnprocessableEntity());

        mvc.perform(en(get("/api/etablissement/modules"), concerne, administration))
                .andExpect(jsonPath("$[?(@.cle == 'education')].actif").value(false));
        mvc.perform(en(get("/api/education/fiches"), concerne, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isNotFound());
        mvc.perform(en(get("/api/education/fiches"), voisin, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk());

        mvc.perform(en(post("/api/etablissement/modules/education/activation"), concerne, administration))
                .andExpect(status().isNoContent());
        mvc.perform(en(get("/api/education/fiches"), concerne, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk());

        mvc.perform(en(get("/api/etablissement/modules/libelles"), concerne, administration))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.cle == 'telesurveillance')].libelle")
                        .value("Télésurveillance : mesures, protocoles et alertes"))
                .andExpect(jsonPath("$[0].permissions").doesNotExist());

        mvc.perform(en(get("/api/etablissement/modules"), concerne, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/etablissement/modules/libelles"), concerne, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
        mvc.perform(en(post("/api/etablissement/modules/education/desactivation"), concerne, "ROLE_TS_PILOTAGE"))
                .andExpect(status().isForbidden());
    }
}
