package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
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
 * US-630 (ADR-0250) — la facturation des usagers par HTTP sur la vraie base, sous la sécurité au niveau des lignes :
 * l'exploitation saisit la grille, lit les totaux, clôt le mois et émet un avoir, sans jamais recevoir le détail;
 * l'administration de l'établissement lit son détail pseudonymisé et l'exporte; un autre établissement et une
 * intervenante sont refusés.
 */
@AutoConfigureMockMvc
@DisplayName("Facturation des usagers court et long terme par HTTP, sur PostgreSQL (US-630)")
class FacturationDesUsagersSurPostgresTest extends SurPostgresReel {

    private static final String MOIS = "2026-11";

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate base;
    @Autowired private CloisonnementDeLaBase cloisonnement;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                    IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai.630." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", etablissement.code()).header("X-Telesoin-Roles", role)
                .header("Accept-Language", "fr-CA").contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder exploitation(MockHttpServletRequestBuilder requete) {
        return en(requete, IdentifiantEtablissement.capitaleNationale(), "ROLE_TS_SUPER_ADMIN");
    }

    private static String deLExploitation(IdentifiantEtablissement etablissement) {
        return "/api/exploitation/facturation-des-usagers/etablissements/" + etablissement.code();
    }

    /** Un établissement sous contrat, sa grille de prix au modèle par usager, et un usager suivi depuis octobre. */
    private IdentifiantEtablissement sousContrat(IdentifiantUsager[] suivi) throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        mvc.perform(exploitation(put("/api/exploitation/etablissements/" + ici.code() + "/contrat")).content("""
                        {"lot":"Lot 1","debut":"2026-01-01","fin":"2030-12-31","optionsPrevues":0,
                         "plafondDeLicences":null,"seuilDAlerte":90,"regionDHebergement":"Canada — Québec"}"""))
                .andExpect(status().isOk());
        mvc.perform(exploitation(put(deLExploitation(ici) + "/grille")).content("""
                        {"modele":"USAGERS","seuilDAlerte":80,"prix":[
                          {"item":11,"annee":1,"coutUnitaireAnnuel":"120","volume":3715},
                          {"item":12,"annee":1,"coutUnitaireAnnuel":"60","volume":1412}]}"""))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enVigueur.version").value(1));
        suivi[0] = inscritAuRegistre(ici);
        cloisonnement.contourner(MotifDeContournement.MIGRATION, () -> base.update("insert into episode_suivi "
                        + "(id, usager_id, etablissement, etat, active_a) values (?, ?, ?, 'ACTIF', ?)",
                UUID.randomUUID(), suivi[0].valeur(), ici.code(),
                Timestamp.from(Instant.parse("2026-10-01T17:00:00Z"))));
        return ici;
    }

    @Test
    @DisplayName("l'exploitation lit les totaux, clôt le mois et émet un avoir; elle ne reçoit jamais le détail")
    void lExploitationNeVoitQueLesTotaux() throws Exception {
        IdentifiantUsager[] suivi = new IdentifiantUsager[1];
        IdentifiantEtablissement ici = sousContrat(suivi);
        String releve = deLExploitation(ici) + "/releves/" + MOIS;

        String totaux = mvc.perform(exploitation(get(releve))).andExpect(status().isOk())
                .andExpect(jsonPath("$.etat").value("PROVISOIRE"))
                .andExpect(jsonPath("$.totaux.longTerme.facturables").value(1))
                .andExpect(jsonPath("$.totaux.longTerme.montant").value("10.00"))
                .andExpect(jsonPath("$.totaux.montantTotal").value("10.00"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(totaux).doesNotContain("pseudonyme").doesNotContain(suivi[0].valeur().toString());

        mvc.perform(exploitation(post(releve + "/cloture"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.etat").value("CLOS"))
                .andExpect(jsonPath("$.cloture.integre").value(true));
        mvc.perform(exploitation(post(releve + "/cloture"))).andExpect(status().is4xxClientError());
        mvc.perform(exploitation(post(releve + "/avoirs")).content("{\"montant\":\"2.50\",\"motif\":\"Geste commercial\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.montantNet").value("7.50"));
        mvc.perform(exploitation(post(releve + "/avoirs")).content("{\"montant\":\"8\",\"motif\":\"Trop\"}"))
                .andExpect(status().is4xxClientError());
        mvc.perform(exploitation(get(deLExploitation(ici) + "/releves"))).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].mois").value(MOIS)).andExpect(jsonPath("$[0].montantNet").value("7.50"));

        String csv = mvc.perform(exploitation(get(releve + "/export").param("format", "CSV")))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"releve-" + ici.code()
                        + "-" + MOIS + "-totaux.csv\""))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).contains("Montant total").doesNotContain("Pseudonyme");

        mvc.perform(exploitation(get("/api/facturation-des-usagers/releves/" + MOIS + "/lignes")))
                .andExpect(status().isForbidden());
        mvc.perform(exploitation(get("/api/exploitation/facturation-des-usagers/tableau-de-bord").param("mois", MOIS)))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("l'administration de l'établissement lit et exporte son détail pseudonymisé; personne d'autre")
    void lEtablissementSeulVoitSonDetail() throws Exception {
        IdentifiantUsager[] suivi = new IdentifiantUsager[1];
        IdentifiantEtablissement ici = sousContrat(suivi);
        String releves = "/api/facturation-des-usagers/releves/" + MOIS;

        String lignes = mvc.perform(en(get(releves + "/lignes"), ici, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elements[0].type").value("LONG_TERME"))
                .andExpect(jsonPath("$.elements[0].pseudonyme").isString())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(lignes).doesNotContain(suivi[0].valeur().toString());
        mvc.perform(en(get(releves), ici, "ROLE_TS_ADMINISTRATION")).andExpect(status().isOk())
                .andExpect(jsonPath("$.totaux.montantTotal").value("10.00"));
        String json = mvc.perform(en(get(releves + "/export").param("format", "JSON"), ici, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(json).contains("pseudonyme").doesNotContain(suivi[0].valeur().toString());
        mvc.perform(en(get(releves + "/export").param("format", "PDF"), ici, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isOk()).andExpect(header().string("Content-Type", "application/pdf"));

        mvc.perform(en(get(releves + "/lignes"), ici, "ROLE_TS_INTERVENANT")).andExpect(status().isForbidden());
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        mvc.perform(en(get(releves + "/lignes"), ailleurs, "ROLE_TS_ADMINISTRATION"))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("la grille se relit; une intervenante déclare le court terme, que le relevé facture alors")
    void leTypeDeSuiviDeclareEstFacture() throws Exception {
        IdentifiantUsager[] suivi = new IdentifiantUsager[1];
        IdentifiantEtablissement ici = sousContrat(suivi);
        mvc.perform(exploitation(get(deLExploitation(ici) + "/grille"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.enVigueur.prix.length()").value(2))
                .andExpect(jsonPath("$.versions.length()").value(1));

        String type = "/api/suivis/" + suivi[0].valeur() + "/type-de-suivi";
        mvc.perform(en(get(type), ici, "ROLE_TS_INTERVENANT")).andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("LONG_TERME")).andExpect(jsonPath("$.declare").value(false));
        mvc.perform(en(put(type), ici, "ROLE_TS_INTERVENANT").content("""
                        {"finPrevue":"2026-12-15","type":"COURT_TERME","motif":"Suivi post-opératoire"}"""))
                .andExpect(status().isOk()).andExpect(jsonPath("$.type").value("COURT_TERME"))
                .andExpect(jsonPath("$.historique.length()").value(1));
        mvc.perform(en(put(type), ici, "ROLE_TS_ADMINISTRATION").content("{\"type\":\"LONG_TERME\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(exploitation(get(deLExploitation(ici) + "/releves/" + MOIS))).andExpect(status().isOk())
                .andExpect(jsonPath("$.totaux.courtTerme.facturables").value(1))
                .andExpect(jsonPath("$.totaux.longTerme.facturables").value(0));
    }
}
