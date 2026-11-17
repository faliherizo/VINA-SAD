package ca.vinaitsolution.telesoin.persistance;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
 * FONC-S02 — de l'acte à sa trace, sur la vraie base, à travers HTTP.
 */
@AutoConfigureMockMvc
@DisplayName("Journal détaillé sur PostgreSQL (FONC-S02)")
class JournalDetailleSurPostgresTest extends SurPostgresReel {

    @Autowired private MockMvc mvc;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement,
                                                   String utilisateur, String roles) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", roles);
    }

    @Test
    @DisplayName("l'acte d'une intervenante paraît au journal de son établissement, et nulle part ailleurs")
    void delActeASaTrace() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();

        mvc.perform(en(get("/api/tableau-bord/cohorte"), ici, "inf.journal", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk());

        mvc.perform(en(get("/api/utilisation/journal"), ici, "admin.journal", "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elements[?(@.auteur == 'inf.journal')].acte")
                        .value("CONSULTER_COHORTE"))
                .andExpect(jsonPath("$.elements[?(@.auteur == 'inf.journal')].reussi").value(true));

        mvc.perform(en(get("/api/utilisation/journal"), ailleurs, "admin.ailleurs", "ROLE_TS_PILOTAGE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elements[?(@.auteur == 'inf.journal')]").isEmpty());
    }

    @Test
    @DisplayName("la consultation du journal y laisse elle-même sa trace; les bornes sont des jours inclus")
    void consultationTracee() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();

        mvc.perform(en(get("/api/utilisation/journal"), ici, "admin.premiere", "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk());

        String aujourdhui = java.time.LocalDate.now(java.time.ZoneId.of("America/Toronto")).toString();
        mvc.perform(en(get("/api/utilisation/journal").param("du", aujourdhui).param("au", aujourdhui),
                        ici, "admin.seconde", "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elements[?(@.auteur == 'admin.premiere')].acte")
                        .value("CONSULTER_LE_JOURNAL"));
    }

    @Test
    @DisplayName("réservé à l'administration et au pilotage; une période trop longue est refusée")
    void refus() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();

        mvc.perform(en(get("/api/utilisation/journal"), ici, "inf", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/utilisation/journal"), ici, "extr", "ROLE_TS_EXTRACTION"))
                .andExpect(status().isForbidden());
        mvc.perform(en(get("/api/utilisation/journal").param("du", "2024-01-01").param("au", "2026-01-01"),
                        ici, "admin", "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isUnprocessableEntity());
    }
}
