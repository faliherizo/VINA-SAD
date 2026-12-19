package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Le geste « Afficher le NAM » sur la vraie base (maquette E05, Q-E05-2; ADR-0181, note 3) : le NAM entier est
 * rendu, l'acte entre au journal d'utilisation — auteur, usager, réussite —, la ligne ne recopie jamais le NAM, et
 * les tentatives refusées (permission absente, autre établissement) y entrent aussi.
 */
@AutoConfigureMockMvc
@DisplayName("Affichage du NAM consigné au journal, sur PostgreSQL (Q-E05-2)")
class AffichageDuNamSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String ACTE = "CONSULTER_LE_NAM_D_UN_USAGER";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                      IdentifiantEtablissement etablissement, String auteur,
                                                      String role) {
        return requete.header("X-Telesoin-Utilisateur", auteur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    /* Un NAM valide propre à l'essai : le chiffre de contrôle se cherche, il ne se recopie pas. */
    private static String nam() {
        String debut = "AFNA4803%02d".formatted(1 + Math.floorMod(UUID.randomUUID().hashCode(), 28)) + "1";
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private String inscrire(IdentifiantEtablissement etablissement, String nam) throws Exception {
        String corps = mvc.perform(comme(post("/api/registre-usagers"), etablissement, "essai.inscription",
                        "ROLE_TS_INSCRIPTION")
                        .content(JSON.writeValueAsString(Map.of("nam", nam, "nom", "Tremblay", "prenom", "Louise",
                                "dateDeNaissance", "1948-03-12"))))
                .andExpect(status().is2xxSuccessful()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        return JSON.readTree(corps).get("identifiant").asString();
    }

    @Test
    @DisplayName("le NAM entier est rendu, et le geste — réussi ou refusé — entre au journal sans le NAM")
    void gesteJournalise() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String nam = nam();
        String louise = inscrire(ici, nam);
        String adresse = "/api/registre-usagers/" + louise + "/fiche/affichage-du-nam";

        mvc.perform(comme(post(adresse), ici, "essai.nam.inf", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nam").value(nam))
                .andExpect(jsonPath("$.namFormate").value(nam.substring(0, 4) + "-" + nam.substring(4, 8) + "-"
                        + nam.substring(8)));
        // Refus par défaut : l'administration ne lit pas la fiche.
        mvc.perform(comme(post(adresse), ici, "essai.nam.admin", "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isForbidden());
        // Cloisonnement : l'intervenante d'un autre établissement ne trouve pas l'usagère.
        mvc.perform(comme(post(adresse), nouvelEtablissement(), "essai.nam.voisine", "ROLE_TS_INTERVENANT"))
                .andExpect(status().isNotFound());

        List<Map<String, Object>> traces = jdbc.queryForList("select auteur, reussi from journal_utilisation "
                + "where etablissement = ? and usager_id = ? and acte = ?", ici.code(), UUID.fromString(louise), ACTE);
        assertThat(traces).extracting(trace -> trace.get("auteur") + "|" + trace.get("reussi"))
                .containsExactlyInAnyOrder("essai.nam.inf|true", "essai.nam.admin|false");
        List<Map<String, Object>> lignes = jdbc.queryForList("select * from journal_utilisation "
                + "where usager_id = ? and acte = ?", UUID.fromString(louise), ACTE);
        assertThat(lignes).isNotEmpty().allSatisfy(ligne -> assertThat(ligne.values())
                .as("la ligne du journal ne recopie pas le NAM").noneMatch(valeur -> valeur != null
                        && valeur.toString().replace("-", "").contains(nam)));
    }
}
