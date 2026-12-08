package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * US-586 (Devis 14.8, 17.1; ADR-0187) — les travaux planifiés sur la vraie base, à travers HTTP : fenêtres inscrites
 * avec leur portée (Liquibase 231), avis consignés et cloisonnés par établissement, bandeau limité à l'établissement de
 * la personne, fenêtre figée par la base, plafond mensuel et exclusions du mois.
 *
 * <p>La base est partagée par les essais : chaque essai nomme ses propres établissements, et les fenêtres exclues du
 * calcul tombent dans un mois lointain tiré au hasard, pour qu'aucun plafond n'en croise un autre.
 */
@AutoConfigureMockMvc
@DisplayName("Travaux planifiés sur PostgreSQL (US-586)")
class TravauxPlanifiesSurPostgresTest extends SurPostgresReel {

    private static final String TRAVAUX = "/api/exploitation/travaux-planifies";
    private static final ZoneId MONTREAL = ZoneId.of("America/Toronto");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate base;
    @Autowired private CloisonnementDeLaBase cloisonnement;

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete, IdentifiantEtablissement ou,
                                                    String role) {
        return requete.header("X-Telesoin-Utilisateur", "personne." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", ou.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder exploitation(MockHttpServletRequestBuilder requete) {
        return en(requete, IdentifiantEtablissement.capitaleNationale(), "ROLE_TS_SUPER_ADMIN");
    }

    private static String fenetre(String environnement, Instant debut, long minutes, String portee,
                                  boolean urgente, boolean exclue) {
        return """
                {"environnement":"%s","debut":"%s","fin":"%s",%s,"motif":"Mise à niveau de PostgreSQL",
                 "motifEnAnglais":"PostgreSQL upgrade","urgente":%s,"exclueDuCalcul":%s}"""
                .formatted(environnement, debut, debut.plus(minutes, ChronoUnit.MINUTES), portee, urgente, exclue);
    }

    private static String des(IdentifiantEtablissement... etablissements) {
        StringBuilder codes = new StringBuilder();
        for (IdentifiantEtablissement etablissement : etablissements) {
            codes.append(codes.isEmpty() ? "" : ",").append('"').append(etablissement.code()).append('"');
        }
        return "\"touteLaPlateforme\":false,\"etablissements\":[" + codes + "]";
    }

    /**
     * Une année propre à chaque appel, après un départ tiré au sort : le plafond de 4 h exclues par mois vaut pour toute
     * la plateforme, et deux essais tombés sur le même mois au hasard se le partageaient (422 sur le second).
     */
    private static final AtomicInteger ANNEES_PRISES = new AtomicInteger(2 + ThreadLocalRandom.current().nextInt(300));

    /** Le 10 d'un mois lointain, à 1 h, heure de Montréal : aucun autre essai n'y exclut de minutes. */
    private static Instant moisLointain() {
        return LocalDate.now(MONTREAL).plusYears(ANNEES_PRISES.getAndIncrement()).withDayOfMonth(10)
                .atTime(1, 0).atZone(MONTREAL).toInstant();
    }

    private String planifier(String corps) throws Exception {
        return mvc.perform(exploitation(post(TRAVAUX)).content(corps)).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    @DisplayName("l'annonce avise chaque contact des établissements nommés; les avis restent à leur établissement")
    void annonceEtAvisCloisonnes() throws Exception {
        IdentifiantEtablissement a = nouvelEtablissement();
        IdentifiantEtablissement b = nouvelEtablissement();
        mvc.perform(exploitation(put("/api/exploitation/etablissements/" + a.code() + "/contacts")).content("""
                        {"contacts":[{"fonction":"Contrat","nom":"Line Arsenault","courriel":"l@sante.quebec"},
                                     {"fonction":"Technique","nom":"Paul Roy","courriel":"p@sante.quebec"}]}"""))
                .andExpect(status().isOk());

        String vue = planifier(fenetre("PRODUCTION", moisLointain(), 120, des(a, b), false, true));
        String identifiant = JsonPath.read(vue, "$.identifiant");
        assertThat((Integer) JsonPath.read(vue, "$.avis.sansRelais")).as("aucun relais SMTP dans les essais").isEqualTo(2);
        assertThat(JsonPath.<java.util.List<String>>read(vue, "$.avis.etablissementsSansContact"))
                .containsExactly(b.code());
        assertThat(JsonPath.<java.util.List<String>>read(vue, "$.etablissements"))
                .containsExactlyInAnyOrder(a.code(), b.code());

        assertThat(avisVusSous(a, identifiant)).isEqualTo(2);
        assertThat(avisVusSous(b, identifiant)).as("la sécurité au niveau des lignes cache les avis de A à B")
                .isEqualTo(1);
        mvc.perform(exploitation(get(TRAVAUX)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.regles.plafondMensuelEnMinutes").value(240))
                .andExpect(jsonPath("$.fenetres[?(@.identifiant == '" + identifiant + "')].motifEnAnglais")
                        .value("PostgreSQL upgrade"));
        assertThat(base.queryForObject("select count(*) from journal_utilisation where acte = 'PLANIFIER_DES_TRAVAUX' "
                + "and auteur = 'personne.role_ts_super_admin' and reussi", Long.class)).isPositive();
    }

    @Test
    @DisplayName("le bandeau ne montre à une personne que les travaux de son établissement")
    void bandeauLimiteALEtablissement() throws Exception {
        IdentifiantEtablissement a = nouvelEtablissement();
        IdentifiantEtablissement c = nouvelEtablissement();
        Instant demain = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);
        String identifiant = JsonPath.read(planifier(fenetre("ESSAI_ET_FORMATION", demain, 60, des(a), true, false)),
                "$.identifiant");

        String vuParA = mvc.perform(en(get("/api/travaux-annonces"), a, "ROLE_TS_INTERVENANT"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(JsonPath.<java.util.List<String>>read(vuParA, "$[*].identifiant")).contains(identifiant);
        String vuParC = mvc.perform(en(get("/api/travaux-annonces"), c, "ROLE_TS_USAGER"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(JsonPath.<java.util.List<String>>read(vuParC, "$[*].identifiant")).doesNotContain(identifiant);

        mvc.perform(en(get(TRAVAUX), a, "ROLE_TS_ADMINISTRATION")).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("annulée une fois, la fenêtre est figée : la base refuse de la modifier ou de la retirer")
    void annulationEtFenetreFigee() throws Exception {
        IdentifiantEtablissement a = nouvelEtablissement();
        String identifiant = JsonPath.read(planifier(fenetre("PRODUCTION", moisLointain(), 60, des(a), false, false)),
                "$.identifiant");
        mvc.perform(exploitation(post(TRAVAUX + "/" + identifiant + "/annulation")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.etat").value("ANNULEE"));
        mvc.perform(exploitation(post(TRAVAUX + "/" + identifiant + "/annulation")))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(exploitation(post(TRAVAUX + "/" + UUID.randomUUID() + "/annulation")))
                .andExpect(status().isNotFound());
        assertThat(base.queryForObject("select count(*) from avis_de_travaux where fenetre = ?::uuid "
                + "and nature = 'ANNULATION'", Long.class, identifiant)).isOne();

        assertThatThrownBy(() -> base.update("update fenetre_de_travaux set motif = 'autre' where identifiant = ?::uuid",
                identifiant)).hasMessageContaining("ne change que par son annulation");
        assertThatThrownBy(() -> base.update("delete from fenetre_de_travaux where identifiant = ?::uuid",
                identifiant)).hasMessageContaining("ne se retire pas");
    }

    @Test
    @DisplayName("le plafond de 4 h par mois se juge sur la base; les exclusions du mois en rendent le compte")
    void plafondEtExclusions() throws Exception {
        IdentifiantEtablissement a = nouvelEtablissement();
        Instant debut = moisLointain();
        planifier(fenetre("PRODUCTION", debut, 180, des(a), false, true));
        mvc.perform(exploitation(post(TRAVAUX)).content(fenetre("PRODUCTION", debut.plus(2, ChronoUnit.DAYS), 90,
                        des(a), false, true)))
                .andExpect(status().isUnprocessableEntity());
        mvc.perform(exploitation(post(TRAVAUX)).content(fenetre("PRODUCTION", debut.plus(2, ChronoUnit.DAYS), 60,
                        des(a), false, true)))
                .andExpect(status().isCreated());

        String mois = debut.atZone(MONTREAL).toLocalDate().toString().substring(0, 7);
        mvc.perform(exploitation(get(TRAVAUX + "/exclusions").param("environnement", "PRODUCTION")
                        .param("mois", mois)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minutesExclues").value(240))
                .andExpect(jsonPath("$.fenetres.length()").value(2));
    }

    @Test
    @DisplayName("un avis trop tardif est refusé; un établissement inconnu aussi")
    void refus() throws Exception {
        mvc.perform(exploitation(post(TRAVAUX)).content(fenetre("PRODUCTION",
                        Instant.now().plus(3, ChronoUnit.DAYS), 60, "\"touteLaPlateforme\":true", false, false)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("30 jours ouvrables")));
        mvc.perform(exploitation(post(TRAVAUX)).content(fenetre("PRODUCTION", moisLointain(), 60,
                        des(new IdentifiantEtablissement("INCONNU-" + UUID.randomUUID().toString().substring(0, 6))),
                        false, false)))
                .andExpect(status().isNotFound());
    }

    private long avisVusSous(IdentifiantEtablissement portee, String fenetre) {
        return cloisonnement.restreindreA(portee, () -> base.queryForObject(
                "select count(*) from avis_de_travaux where fenetre = ?::uuid", Long.class, fenetre));
    }
}
