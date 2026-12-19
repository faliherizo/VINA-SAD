package ca.vinaitsolution.telesoin.bdd.travaux;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.StreamSupport;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes des points d'entrée des travaux planifiés et du bandeau (US-586, ADR-0187). Chaque scénario tire son mois
 * lointain : les fenêtres exclues d'un scénario ne pèsent pas sur le plafond d'un autre, la base étant partagée.
 */
public class EtapesDesPointsDEntreeDesTravauxPlanifies {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String TRAVAUX = "/api/exploitation/travaux-planifies";
    private static final ZoneId MONTREAL = ZoneId.of("America/Toronto");

    /**
     * Une année par scénario : les exclusions d'un mois se cumulent pour toute la plateforme, et deux scénarios tombés
     * au hasard sur le même mois additionnaient leurs minutes. Le départ est tiré pour une base déjà employée.
     */
    private static final AtomicInteger ANNEES = new AtomicInteger(2 + ThreadLocalRandom.current().nextInt(400));

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final String exploitant = "exploitant." + UUID.randomUUID().toString().substring(0, 8);
    private final Instant moisDuScenario = LocalDate.now(MONTREAL)
            .plusYears(ANNEES.getAndIncrement()).withDayOfMonth(10).atTime(1, 0)
            .atZone(MONTREAL).toInstant();
    private IdentifiantEtablissement etablissement;
    private String fenetre;
    private MockHttpServletResponse reponse;
    private int annonces;

    public EtapesDesPointsDEntreeDesTravauxPlanifies(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                                    DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement sans contact")
    public void etablissement() {
        etablissement = etablissements.nouveau();
    }

    @Etantdonné("l'exploitation a annoncé {int} minutes de travaux exclus du calcul en production, dans le mois du scénario")
    public void aAnnonce(int minutes) throws Exception {
        annoncerExclus(minutes);
        exiger(201);
    }

    @Quand("l'exploitation annonce {int} minutes de travaux exclus du calcul en production, dans le mois du scénario")
    public void annoncerExclus(int minutes) throws Exception {
        Instant debut = moisDuScenario.plus(annonces++, ChronoUnit.DAYS);
        annoncer(corps("PRODUCTION", debut, minutes, false, true, "\"Mise à niveau de PostgreSQL\""),
                "ROLE_TS_SUPER_ADMIN");
    }

    @Quand("l'exploitation annonce des travaux sans motif")
    public void sansMotif() throws Exception {
        annoncer(corps("PRODUCTION", moisDuScenario, 60, false, false, "null"), "ROLE_TS_SUPER_ADMIN");
    }

    @Quand("l'administration d'un établissement annonce des travaux")
    public void parLAdministration() throws Exception {
        annoncer(corps("PRODUCTION", moisDuScenario, 60, false, false, "\"Mise à niveau\""), "ROLE_TS_ADMINISTRATION");
    }

    @Quand("l'exploitation annonce des travaux en production qui commencent dans {int} jours")
    public void tropTard(int jours) throws Exception {
        annoncer(corps("PRODUCTION", Instant.now().plus(jours, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES), 60,
                false, false, "\"Mise à niveau\""), "ROLE_TS_SUPER_ADMIN");
    }

    @Etantdonné("l'exploitation a annoncé des travaux urgents en essai et formation, demain")
    public void urgentsDemain() throws Exception {
        annoncer(corps("ESSAI_ET_FORMATION", Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES),
                60, true, false, "\"Correctif de sécurité\""), "ROLE_TS_SUPER_ADMIN");
        exiger(201);
    }

    @Quand("l'exploitation annule la fenêtre")
    public void annuler() throws Exception {
        reponse = mvc.perform(en(post(TRAVAUX + "/" + fenetre + "/annulation"), "ROLE_TS_SUPER_ADMIN"))
                .andReturn().getResponse();
    }

    @Quand("l'exploitation annule une fenêtre inconnue")
    public void annulerInconnue() throws Exception {
        fenetre = UUID.randomUUID().toString();
        annuler();
    }

    @Quand("une intervenante de l'établissement lit les travaux annoncés")
    public void bandeau() throws Exception {
        reponse = mvc.perform(en(get("/api/travaux-annonces"), "ROLE_TS_INTERVENANT")).andReturn().getResponse();
    }

    @Quand("l'exploitation lit les exclusions du mois du scénario en production")
    public void exclusions() throws Exception {
        exclusionsDe(moisDuScenario.atZone(MONTREAL).toLocalDate().toString().substring(0, 7));
    }

    @Quand("l'exploitation lit les exclusions du mois {string} en production")
    public void exclusionsDe(String mois) throws Exception {
        reponse = mvc.perform(en(get(TRAVAUX + "/exclusions").param("environnement", "PRODUCTION")
                .param("mois", mois), "ROLE_TS_SUPER_ADMIN")).andReturn().getResponse();
    }

    @Alors("la réponse des travaux est {int}")
    public void statut(int attendu) throws Exception {
        exiger(attendu);
    }

    @Alors("la fenêtre est planifiée et l'établissement figure parmi ceux sans contact")
    public void planifiee() throws Exception {
        JsonNode vue = lu();
        assertThat(vue.get("etat").asString()).isEqualTo("PLANIFIEE");
        assertThat(StreamSupport.stream(vue.get("avis").get("etablissementsSansContact").spliterator(), false)
                .map(JsonNode::asText)).containsExactly(etablissement.code());
    }

    @Alors("la fenêtre est annulée")
    public void annulee() throws Exception {
        assertThat(lu().get("etat").asString()).isEqualTo("ANNULEE");
    }

    @Alors("l'acte {string} est journalisé")
    public void journalise(String acte) {
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where auteur = ? and acte = ? "
                + "and reussi", Long.class, exploitant, acte)).isPositive();
    }

    @Alors("la fenêtre figure parmi les travaux annoncés")
    public void figure() throws Exception {
        assertThat(StreamSupport.stream(lu().spliterator(), false).map(annonce -> annonce.get("identifiant").asString()))
                .contains(fenetre);
    }

    @Alors("{int} minutes sont exclues")
    public void minutesExclues(int minutes) throws Exception {
        assertThat(lu().get("minutesExclues").asInt()).isEqualTo(minutes);
    }

    private String corps(String environnement, Instant debut, int minutes, boolean urgente, boolean exclue,
                         String motif) {
        return """
                {"environnement":"%s","debut":"%s","fin":"%s","touteLaPlateforme":false,"etablissements":["%s"],
                 "motif":%s,"urgente":%s,"exclueDuCalcul":%s}"""
                .formatted(environnement, debut, debut.plus(minutes, ChronoUnit.MINUTES), etablissement.code(), motif,
                        urgente, exclue);
    }

    private void annoncer(String corps, String role) throws Exception {
        reponse = mvc.perform(en(post(TRAVAUX), role).content(corps)).andReturn().getResponse();
        if (reponse.getStatus() == 201) {
            fenetre = lu().get("identifiant").asString();
        }
    }

    private JsonNode lu() throws Exception {
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
    }

    private void exiger(int statut) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(statut);
    }

    private MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete, String role) {
        IdentifiantEtablissement ou = etablissement == null ? IdentifiantEtablissement.capitaleNationale()
                : etablissement;
        String auteur = "ROLE_TS_SUPER_ADMIN".equals(role) ? exploitant : "personne." + UUID.randomUUID();
        return requete.header("X-Telesoin-Utilisateur", auteur).header("X-Telesoin-Etablissement", ou.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }
}
