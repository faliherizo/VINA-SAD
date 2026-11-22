package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.cles.EvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.NatureDEvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Registre des clés sur PostgreSQL (Devis 16.10, ADR-0060, Liquibase 104) et son point d'entrée d'exploitation : en
 * ajout seul, dans l'ordre, sans clé; lu par l'exploitation seulement; la rotation sans clé générée est refusée.
 */
@AutoConfigureMockMvc
@DisplayName("Registre des clés sur PostgreSQL (Devis 16.10, Liquibase 104)")
class RegistreDesClesSurPostgresTest extends SurPostgresReel {

    @Autowired private RegistreDesCles registre;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai.cles")
                .header("X-Telesoin-Etablissement", IdentifiantEtablissement.capitaleNationale().code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }

    @Test
    @DisplayName("les événements se relisent dans l'ordre, par établissement, et ne se réécrivent pas")
    void registre() {
        IdentifiantEtablissement ici = new IdentifiantEtablissement("SQ-CLES-" + System.nanoTime() % 100000);
        Instant le = Instant.now().truncatedTo(ChronoUnit.MICROS);
        EvenementDeCle generee = new EvenementDeCle(UUID.randomUUID(), ici, NatureDEvenementDeCle.GENEREE,
                "https://coffre/keys/telesoin/v1", "systeme", le, "Premier chiffrement");
        EvenementDeCle detruite = new EvenementDeCle(UUID.randomUUID(), ici, NatureDEvenementDeCle.DETRUITE, null,
                "exploitation", le.plusSeconds(60), "Destruction de fin de contrat : effacement cryptographique");
        registre.consigner(detruite);
        registre.consigner(generee);

        assertThat(registre.historique(ici)).containsExactly(generee, detruite);
        assertThat(registre.historique(IdentifiantEtablissement.abitibiTemiscamingue())).doesNotContain(generee);
        assertThatThrownBy(() -> jdbc.update("update registre_des_cles set motif = 'x' where identifiant = ?",
                generee.identifiant())).hasMessageContaining("ajout seul");
        assertThatThrownBy(() -> jdbc.update("delete from registre_des_cles where identifiant = ?",
                generee.identifiant())).hasMessageContaining("ajout seul");
    }

    @Test
    @DisplayName("l'exploitation lit le registre et ne fait pas pivoter une clé jamais générée; personne d'autre n'y accède")
    void exploitation() throws Exception {
        mvc.perform(comme(get("/api/exploitation/etablissements/SQ-CN/cles"), "ROLE_TS_SUPER_ADMIN"))
                .andExpect(status().isOk()).andExpect(jsonPath("$").isArray());
        mvc.perform(comme(post("/api/exploitation/etablissements/SQ-NEUF/cles/rotation"), "ROLE_TS_SUPER_ADMIN")
                        .content("{\"motif\":\"Rotation annuelle\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("rien à pivoter")));
        mvc.perform(comme(post("/api/exploitation/etablissements/SQ-CN/cles/rotation"), "ROLE_TS_SUPER_ADMIN")
                .content("{\"motif\":\" \"}")).andExpect(status().isBadRequest());
        mvc.perform(comme(get("/api/exploitation/etablissements/SQ-CN/cles"), "ROLE_TS_PILOTAGE"))
                .andExpect(status().isForbidden());
    }
}
