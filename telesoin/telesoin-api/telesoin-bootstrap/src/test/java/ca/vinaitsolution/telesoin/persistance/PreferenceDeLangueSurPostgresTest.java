package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.infrastructure.persistance.PreferencesDeLangueJdbc;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Critère 1.2 (ADR-0120) — la langue de l'interface retenue au profil, sur la vraie base : écrite dans le compte
 * de la personne seule, relue, refusée hors des langues livrées et pour une identité sans compte.
 */
@AutoConfigureMockMvc
@DisplayName("Langue retenue au profil sur PostgreSQL (critère 1.2, ADR-0120)")
class PreferenceDeLangueSurPostgresTest extends SurPostgresReel {

    private static final IdentifiantEtablissement CAPITALE = IdentifiantEtablissement.capitaleNationale();

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PreferencesDeLangueJdbc depot;

    private static MockHttpServletRequestBuilder de(MockHttpServletRequestBuilder requete, String personne) {
        return requete.header("X-Telesoin-Utilisateur", personne)
                .header("X-Telesoin-Etablissement", CAPITALE.code())
                .header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT")
                .contentType(MediaType.APPLICATION_JSON);
    }

    @AfterEach
    void oublier() {
        jdbc.update("update compte_utilisateur set langue_preferee = null where identifiant_metier in (?, ?)",
                "inf.tremblay", "dr.gagnon");
    }

    @Test
    @DisplayName("choisie par la personne, retenue à son compte seul, relue à la lecture suivante")
    void choisirPuisRelire() throws Exception {
        mvc.perform(de(get("/api/mon-compte/langue"), "inf.tremblay"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.langue").doesNotExist())
                .andExpect(jsonPath("$.offertes[0]").value("en"))
                .andExpect(jsonPath("$.offertes[1]").value("fr"));

        mvc.perform(de(put("/api/mon-compte/langue"), "inf.tremblay").content("{\"langue\":\"en\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.langue").value("en"));

        mvc.perform(de(get("/api/mon-compte/langue"), "inf.tremblay")).andExpect(jsonPath("$.langue").value("en"));
        mvc.perform(de(get("/api/mon-compte/langue"), "dr.gagnon")).andExpect(jsonPath("$.langue").doesNotExist());
        assertThat(jdbc.queryForObject("select langue_preferee from compte_utilisateur where identifiant = 'inf.tremblay'",
                String.class)).isEqualTo("en");
    }

    @Test
    @DisplayName("une langue non livrée est refusée (422) et rien n'est écrit")
    void langueNonOfferte() throws Exception {
        mvc.perform(de(put("/api/mon-compte/langue"), "inf.tremblay").content("{\"langue\":\"de\"}"))
                .andExpect(status().isUnprocessableEntity());

        assertThat(depot.preferee(CAPITALE, "inf.tremblay")).isEmpty();
    }

    @Test
    @DisplayName("sans session, la porte est fermée; sans compte qui porte l'identité, le choix est introuvable")
    void sansSessionNiCompte() throws Exception {
        mvc.perform(get("/api/mon-compte/langue")).andExpect(status().isUnauthorized());
        mvc.perform(de(put("/api/mon-compte/langue"), "personne.inconnue").content("{\"langue\":\"en\"}"))
                .andExpect(status().isNotFound());
        assertThatThrownBy(() -> depot.retenir(CAPITALE, "personne.inconnue", new LangueDeLibelle("en")))
                .isInstanceOf(RessourceIntrouvable.class);
    }

    @Test
    @DisplayName("la base elle-même refuse un code qui n'a pas la forme d'une langue")
    void contrainteDeLaColonne() {
        assertThatThrownBy(() -> jdbc.update(
                "update compte_utilisateur set langue_preferee = 'EN' where identifiant = 'inf.tremblay'"))
                .hasMessageContaining("ck_compte_langue_preferee");
    }
}
