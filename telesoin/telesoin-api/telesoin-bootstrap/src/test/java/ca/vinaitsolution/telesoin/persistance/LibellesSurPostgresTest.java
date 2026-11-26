package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Critère 1.2 (ADR-0087) — un libellé de l'interface surchargé par l'administration s'affiche pour son
 * établissement seul, sans redémarrage, se rétablit, et reste à l'historique en ajout seul, sur la vraie base.
 */
@AutoConfigureMockMvc
@DisplayName("Libellés de l'interface sur PostgreSQL (critère 1.2, ADR-0087)")
class LibellesSurPostgresTest extends SurPostgresReel {

    private static final String MENU = "navigation.administration.libelle";
    private static final String BANDEAU = "coquille.environnement.bandeau";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String roles) {
        return requete.header("X-Telesoin-Utilisateur", "admin")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder requete,
                                                      IdentifiantEtablissement etablissement) {
        return en(requete, etablissement, "ROLE_TS_ADMINISTRATION");
    }

    @Test
    @DisplayName("surchargé ici, lu aussitôt par l'interface d'ici, en sa langue; le voisin garde le livré; puis rétabli")
    void surchargerLirePuisRetablir() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement voisin = nouvelEtablissement();

        mvc.perform(admin(get("/api/administration/libelles").param("recherche", "administration"), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.cle == '%s')].traductions[1].livre".formatted(MENU)).value("Administration"));
        mvc.perform(admin(put("/api/administration/libelles/{cle}/fr", MENU), ici).content("{\"valeur\":\"Gestion\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valeur").value("Gestion"))
                .andExpect(jsonPath("$.auteur").value("admin"));

        mvc.perform(en(get("/api/interface/libelles"), ici, "ROLE_TS_INTERVENANT").header("Accept-Language", "fr-CA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['%s']".formatted(MENU)).value("Gestion"));
        mvc.perform(en(get("/api/interface/libelles"), ici, "ROLE_TS_INTERVENANT").header("Accept-Language", "en"))
                .andExpect(jsonPath("$['%s']".formatted(MENU)).value("Administration"));
        mvc.perform(en(get("/api/interface/libelles"), voisin, "ROLE_TS_INTERVENANT"))
                .andExpect(jsonPath("$['%s']".formatted(MENU)).value("Administration"));
        mvc.perform(admin(get("/api/administration/libelles").param("recherche", "gestion"), ici))
                .andExpect(jsonPath("$[?(@.cle == '%s')].traductions[1].surcharge".formatted(MENU)).value("Gestion"));

        mvc.perform(admin(delete("/api/administration/libelles/{cle}/fr", MENU), ici))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.valeur").doesNotExist());
        mvc.perform(en(get("/api/interface/libelles"), ici, "ROLE_TS_INTERVENANT"))
                .andExpect(jsonPath("$['%s']".formatted(MENU)).value("Administration"));
        mvc.perform(admin(get("/api/administration/libelles/{cle}/historique", MENU), ici))
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].valeur").doesNotExist())
                .andExpect(jsonPath("$[1].valeur").value("Gestion"));
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte in "
                + "('SURCHARGER_UN_LIBELLE', 'RETABLIR_UN_LIBELLE')", Long.class, ici.code())).isEqualTo(2L);
    }

    @Test
    @DisplayName("mille caractères se conservent; une lecture inchangée rend 304, une surcharge renouvelle l'empreinte")
    void longueurEtEmpreinte() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String avant = mvc.perform(en(get("/api/interface/libelles"), ici, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk()).andReturn().getResponse().getHeader("ETag");
        mvc.perform(en(get("/api/interface/libelles"), ici, "ROLE_TS_INTERVENANT").header("If-None-Match", avant))
                .andExpect(status().isNotModified());

        mvc.perform(admin(put("/api/administration/libelles/{cle}/fr", MENU), ici)
                        .content("{\"valeur\":\"%s\"}".formatted("x".repeat(1000))))
                .andExpect(status().isOk());

        mvc.perform(en(get("/api/interface/libelles"), ici, "ROLE_TS_INTERVENANT").header("If-None-Match", avant))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$['%s']".formatted(MENU)).value("x".repeat(1000)));
    }

    @Test
    @DisplayName("refus à la frontière : HTML, paramètre perdu, clé inconnue, trop long, rien à rétablir, autre rôle")
    void refus() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();

        mvc.perform(admin(put("/api/administration/libelles/{cle}/fr", MENU), ici)
                        .content("{\"valeur\":\"<b>Gestion</b>\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("texte seul")));
        mvc.perform(admin(put("/api/administration/libelles/{cle}/fr", BANDEAU), ici)
                        .content("{\"valeur\":\"Données fictives\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(containsString("{{environnement}}")));
        mvc.perform(admin(put("/api/administration/libelles/navigation.inconnue/fr"), ici).content("{\"valeur\":\"X\"}"))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(admin(put("/api/administration/libelles/{cle}/fr", MENU), ici)
                        .content("{\"valeur\":\"%s\"}".formatted("x".repeat(1001))))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(admin(delete("/api/administration/libelles/{cle}/en", MENU), ici))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(en(put("/api/administration/libelles/{cle}/fr", MENU), ici, "ROLE_TS_PILOTAGE")
                        .content("{\"valeur\":\"Gestion\"}"))
                .andExpect(status().isForbidden());
        assertThat(jdbc.queryForObject("select count(*) from surcharge_de_libelle where etablissement = ?", Long.class,
                ici.code())).isZero();
    }

    @Test
    @DisplayName("l'historique ne se réécrit pas : la base refuse modification et suppression")
    void ajoutSeul() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        mvc.perform(admin(put("/api/administration/libelles/{cle}/en", MENU), ici).content("{\"valeur\":\"Management\"}"))
                .andExpect(status().isOk());

        assertThatThrownBy(() -> jdbc.update("update surcharge_de_libelle set valeur = 'x' where etablissement = ?",
                ici.code())).hasMessageContaining("immuable");
        assertThatThrownBy(() -> jdbc.update("delete from surcharge_de_libelle where etablissement = ?", ici.code()))
                .hasMessageContaining("immuable");
    }

    /**
     * Essai de sécurité (ADR-0120) : sans session, seuls les libellés livrés de l'écran de connexion se lisent — ni
     * une surcharge d'établissement, ni une autre clé; tout le reste des libellés demeure fermé.
     */
    @Test
    @DisplayName("sans session : les seuls libellés livrés de la connexion, sans surcharge; le reste demeure fermé")
    void avantConnexionSansFuite() throws Exception {
        String identifiant = "ecran.connexion.identifiant";
        mvc.perform(admin(put("/api/administration/libelles/{cle}/fr", identifiant), IdentifiantEtablissement.capitaleNationale())
                        .content("{\"valeur\":\"Code d'accès de la Capitale\"}"))
                .andExpect(status().isOk());
        try {
            mvc.perform(get("/api/interface/libelles/connexion").header("Accept-Language", "fr-CA"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$['%s']".formatted(identifiant)).value("Identifiant"))
                    .andExpect(jsonPath("$['%s']".formatted(MENU)).doesNotExist())
                    .andExpect(jsonPath("$['%s']".formatted(BANDEAU)).doesNotExist());
            String reponse = mvc.perform(get("/api/interface/libelles/connexion").header("Accept-Language", "en"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$['%s']".formatted(identifiant)).value("Identifier"))
                    .andReturn().getResponse().getContentAsString();
            assertThat(reponse).doesNotContain("Capitale").doesNotContain("\"navigation.").doesNotContain("\"coquille.");

            mvc.perform(get("/api/interface/libelles")).andExpect(status().isUnauthorized());
            mvc.perform(put("/api/interface/libelles/connexion").contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().is4xxClientError());
        } finally {
            mvc.perform(admin(delete("/api/administration/libelles/{cle}/fr", identifiant),
                    IdentifiantEtablissement.capitaleNationale()));
        }
    }
}
