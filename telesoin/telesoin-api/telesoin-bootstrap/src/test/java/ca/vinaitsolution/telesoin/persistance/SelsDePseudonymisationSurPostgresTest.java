package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.DepotSelsEnveloppes;
import ca.vinaitsolution.telesoin.domain.cles.EvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.NatureDEvenementDeCle;
import ca.vinaitsolution.telesoin.domain.cles.RegistreDesCles;
import ca.vinaitsolution.telesoin.domain.cles.SelEnveloppe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cles.ContratDuDepotDesSelsEnveloppes;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Sel de pseudonymisation au coffre sur PostgreSQL (Devis 16.10, ADR-0101, Liquibase 142) : les versions enveloppées
 * se relisent dans l'ordre, la première fait foi, la base refuse de les réécrire; le registre des clés accepte les
 * étapes du sel; le renouvellement est réservé à l'exploitation et refusé sans sel généré.
 */
@AutoConfigureMockMvc
@DisplayName("Sel de pseudonymisation au coffre sur PostgreSQL (Liquibase 142)")
class SelsDePseudonymisationSurPostgresTest extends SurPostgresReel {

    @Autowired private DepotSelsEnveloppes depot;
    @Autowired private RegistreDesCles registre;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mvc;

    @Nested
    @DisplayName("Contrat du dépôt, sur l'adaptateur JDBC")
    class Contrat extends ContratDuDepotDesSelsEnveloppes {

        @Override
        protected DepotSelsEnveloppes depot() {
            return depot;
        }

        @Override
        protected IdentifiantEtablissement nouvelEtablissement() {
            return SelsDePseudonymisationSurPostgresTest.this.nouvelEtablissement();
        }
    }

    @Test
    @DisplayName("la base refuse de réécrire, d'effacer ou de tronquer une version du sel")
    void ajoutSeul() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        depot.ajouterSiAbsente(new SelEnveloppe(ici, 1, new CleEnveloppee("cle-v1", new byte[] {1, 2}), "systeme",
                Instant.now().truncatedTo(ChronoUnit.MILLIS)));

        for (String requete : List.of("update sel_de_pseudonymisation set cree_par = 'x' where etablissement = ?",
                "delete from sel_de_pseudonymisation where etablissement = ?")) {
            assertThatThrownBy(() -> jdbc.update(requete, ici.code())).hasMessageContaining("ajout seul");
        }
        assertThatThrownBy(() -> jdbc.update("insert into sel_de_pseudonymisation (etablissement, version, "
                + "version_de_cle, sel_enveloppe, cree_par, cree_a) values (?, 0, 'v', '\\x01', 's', now())", ici.code()))
                .hasMessageContaining("ck_sel_de_pseudonymisation_version");
    }

    @Test
    @DisplayName("le registre des clés consigne la génération et le renouvellement du sel")
    void registre() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        Instant le = Instant.now().truncatedTo(ChronoUnit.MICROS);
        EvenementDeCle genere = new EvenementDeCle(UUID.randomUUID(), ici, NatureDEvenementDeCle.SEL_GENERE, "sel-v1",
                "systeme", le, "Première extraction pseudonymisée");
        EvenementDeCle renouvele = new EvenementDeCle(UUID.randomUUID(), ici, NatureDEvenementDeCle.SEL_RENOUVELE,
                "sel-v2", "exploitation", le.plusSeconds(60), "Nouvelle phase d'évaluation");
        registre.consigner(genere);
        registre.consigner(renouvele);

        assertThat(registre.historique(ici)).containsExactly(genere, renouvele);
    }

    @Test
    @DisplayName("renouveler : refusé sans sel généré, refusé sans motif, réservé à l'exploitation")
    void renouvellement() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String adresse = "/api/exploitation/etablissements/" + ici.code() + "/cles/sel/renouvellement";

        mvc.perform(comme(post(adresse), "ROLE_TS_SUPER_ADMIN").content("{\"motif\":\"Nouvelle phase\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("rien à renouveler")));
        mvc.perform(comme(post(adresse), "ROLE_TS_SUPER_ADMIN").content("{\"motif\":\" \"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(comme(post(adresse), "ROLE_TS_PILOTAGE").content("{\"motif\":\"Nouvelle phase\"}"))
                .andExpect(status().isForbidden());
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai.sel")
                .header("X-Telesoin-Etablissement", IdentifiantEtablissement.capitaleNationale().code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }
}
