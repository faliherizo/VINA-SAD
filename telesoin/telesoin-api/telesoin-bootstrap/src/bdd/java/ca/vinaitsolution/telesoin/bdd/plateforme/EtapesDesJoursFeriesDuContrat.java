package ca.vinaitsolution.telesoin.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.After;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Étapes de « L'exploitation tient les jours fériés du contrat » (US-588, CE-01 à CE-08; ADR-0192). */
public class EtapesDesJoursFeriesDuContrat {

    private static final String JOURS = "/api/exploitation/jours-feries";
    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    private static final Pattern JOUR_ISO = Pattern.compile("(\\d{4}-\\d{2}-\\d{2})");
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final String exploitant = "exploitant." + UUID.randomUUID().toString().substring(0, 8);
    /* Les jours que ce scénario a inscrits : retirés à la fin, pour qu'aucun délai d'un autre n'en dépende. */
    private final List<LocalDate> inscrits = new ArrayList<>();
    private MockHttpServletResponse reponse;
    private LocalDate jour;
    private String annonceDeTravaux;
    private LocalDate premierAdmis;
    private LocalDate nouveauPremierAdmis;

    public EtapesDesJoursFeriesDuContrat(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
    }

    @After
    public void retirerLesJoursDuScenario() {
        inscrits.forEach(inscrit -> jdbc.update("delete from jour_ferie where jour = ? and inscrit_par = ?", inscrit,
                exploitant));
    }

    @Quand("l'exploitation inscrit un jour férié lointain {string}, en anglais {string}")
    public void inscrireLointain(String libelle, String anglais) throws Exception {
        jour = jourLointain();
        inscrire(jour, "{\"jour\":\"%s\",\"libelle\":\"%s\",\"libelleEnAnglais\":\"%s\"}".formatted(jour, libelle,
                anglais), "ROLE_TS_SUPER_ADMIN");
    }

    @Etantdonné("un jour férié lointain inscrit par l'exploitation")
    public void lointainInscrit() throws Exception {
        inscrireLointain("Congé du contrat", "Contract holiday");
        assertThat(reponse.getStatus()).isEqualTo(201);
    }

    @Quand("l'exploitation inscrit de nouveau ce jour férié")
    public void inscrireDeNouveau() throws Exception {
        inscrire(jour, "{\"jour\":\"%s\",\"libelle\":\"Autre libellé\"}".formatted(jour), "ROLE_TS_SUPER_ADMIN");
    }

    @Quand("l'exploitation inscrit le jour férié {string}")
    public void inscrireLe(String jourSaisi) throws Exception {
        inscrire(LocalDate.parse(jourSaisi), "{\"jour\":\"%s\",\"libelle\":\"Congé\"}".formatted(jourSaisi),
                "ROLE_TS_SUPER_ADMIN");
    }

    @Quand("l'exploitation inscrit un jour férié lointain sans libellé")
    public void sansLibelle() throws Exception {
        jour = jourLointain();
        inscrire(jour, "{\"jour\":\"%s\",\"libelle\":\"  \"}".formatted(jour), "ROLE_TS_SUPER_ADMIN");
    }

    @Quand("l'administration d'un établissement inscrit un jour férié lointain")
    public void administrationInscrit() throws Exception {
        jour = jourLointain();
        inscrire(jour, "{\"jour\":\"%s\",\"libelle\":\"Congé\"}".formatted(jour), "ROLE_TS_ADMINISTRATION");
    }

    @Quand("l'administration d'un établissement lit les jours fériés")
    public void administrationLit() throws Exception {
        reponse = mvc.perform(en(get(JOURS), "ROLE_TS_ADMINISTRATION")).andReturn().getResponse();
    }

    @Quand("l'exploitation lit les jours fériés")
    public void exploitationLit() throws Exception {
        reponse = mvc.perform(en(get(JOURS), "ROLE_TS_SUPER_ADMIN")).andReturn().getResponse();
    }

    @Quand("l'exploitation retire ce jour férié")
    public void retirer() throws Exception {
        reponse = mvc.perform(en(delete(JOURS + "/" + jour), "ROLE_TS_SUPER_ADMIN")).andReturn().getResponse();
    }

    @Quand("l'exploitation retire le jour férié {string}")
    public void retirerLe(String jourSaisi) throws Exception {
        reponse = mvc.perform(en(delete(JOURS + "/" + jourSaisi), "ROLE_TS_SUPER_ADMIN")).andReturn().getResponse();
    }

    @Etantdonné("des travaux de production annoncés aujourd'hui pour dans trois jours, refusés avec un premier début admis")
    public void travauxRefuses() throws Exception {
        Instant debut = Instant.now().plus(3, ChronoUnit.DAYS).truncatedTo(ChronoUnit.MINUTES);
        annonceDeTravaux = """
                {"environnement":"PRODUCTION","debut":"%s","fin":"%s","touteLaPlateforme":true,
                 "motif":"Essai du préavis","urgente":false,"exclueDuCalcul":false}"""
                .formatted(debut, debut.plus(1, ChronoUnit.HOURS));
        premierAdmis = premierDebutAdmis();
    }

    @Quand("l'exploitation inscrit comme jour férié le prochain jour ouvrable")
    public void prochainOuvrable() throws Exception {
        LocalDate candidat = LocalDate.now(QUEBEC).plusDays(1);
        while (candidat.getDayOfWeek() == DayOfWeek.SATURDAY || candidat.getDayOfWeek() == DayOfWeek.SUNDAY
                || dejaFerie(candidat)) {
            candidat = candidat.plusDays(1);
        }
        jour = candidat;
        inscrire(jour, "{\"jour\":\"%s\",\"libelle\":\"Congé décrété\"}".formatted(jour), "ROLE_TS_SUPER_ADMIN");
        assertThat(reponse.getStatus()).isEqualTo(201);
    }

    @Quand("la même annonce de travaux est refusée de nouveau")
    public void refuseeDeNouveau() throws Exception {
        nouveauPremierAdmis = premierDebutAdmis();
    }

    @Alors("le premier début admis a reculé")
    public void aRecule() {
        assertThat(nouveauPremierAdmis).isAfter(premierAdmis);
    }

    @Alors("la réponse des jours fériés est {int}")
    public void statut(int attendu) {
        assertThat(reponse.getStatus()).isEqualTo(attendu);
    }

    @Alors("la liste des jours fériés porte ce jour, retirable, avec son libellé anglais")
    public void listePorteCeJour() throws Exception {
        JsonNode inscrit = ligneDe(liste(), jour);
        assertThat(inscrit.get("retirable").asBoolean()).isTrue();
        assertThat(inscrit.get("libelleEnAnglais").asString()).isEqualTo("Boxing Day");
        assertThat(inscrit.get("inscritPar").asString()).isEqualTo(exploitant);
    }

    @Alors("l'acte {string} est journalisé pour les jours fériés")
    public void journalise(String acte) {
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where auteur = ? and acte = ? "
                + "and reussi", Long.class, exploitant, acte)).isPositive();
    }

    @Alors("le jour férié {string} reste inscrit")
    public void resteInscrit(String jourSaisi) {
        assertThat(dejaFerie(LocalDate.parse(jourSaisi))).isTrue();
    }

    @Alors("ce jour n'est pas inscrit")
    public void pasInscrit() {
        assertThat(dejaFerie(jour)).isFalse();
    }

    @Alors("la liste porte le {string}, {string}, en anglais {string}")
    public void listePorte(String jourSaisi, String libelle, String anglais) throws Exception {
        JsonNode ligne = ligneDe(JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8)),
                LocalDate.parse(jourSaisi));
        assertThat(ligne.get("libelle").asString()).isEqualTo(libelle);
        assertThat(ligne.get("libelleEnAnglais").asString()).isEqualTo(anglais);
    }

    @Alors("la liste dit jusqu'à quand elle porte")
    public void couverture() throws Exception {
        JsonNode vue = JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
        assertThat(LocalDate.parse(vue.get("couvertJusquAu").asString())).isAfterOrEqualTo(LocalDate.of(2027, 12, 25));
    }

    private void inscrire(LocalDate inscrit, String corps, String role) throws Exception {
        reponse = mvc.perform(en(post(JOURS), role).content(corps)).andReturn().getResponse();
        if (reponse.getStatus() == 201) {
            inscrits.add(inscrit);
        }
    }

    private LocalDate premierDebutAdmis() throws Exception {
        MockHttpServletResponse refus = mvc.perform(en(post("/api/exploitation/travaux-planifies"),
                "ROLE_TS_SUPER_ADMIN").content(annonceDeTravaux)).andReturn().getResponse();
        assertThat(refus.getStatus()).isEqualTo(422);
        Matcher admis = JOUR_ISO.matcher(JSON.readTree(refus.getContentAsString(StandardCharsets.UTF_8))
                .get("detail").asString());
        assertThat(admis.find()).as("le refus cite le premier début admis").isTrue();
        return LocalDate.parse(admis.group(1));
    }

    private JsonNode liste() throws Exception {
        return JSON.readTree(mvc.perform(en(get(JOURS), "ROLE_TS_SUPER_ADMIN")).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private static JsonNode ligneDe(JsonNode vue, LocalDate cherche) {
        for (JsonNode ligne : vue.get("jours")) {
            if (cherche.toString().equals(ligne.get("jour").asString())) {
                return ligne;
            }
        }
        throw new AssertionError("Le " + cherche + " n'est pas à la liste des jours fériés.");
    }

    private boolean dejaFerie(LocalDate candidat) {
        return jdbc.queryForObject("select count(*) from jour_ferie where jour = ?", Long.class, candidat) > 0;
    }

    private static LocalDate jourLointain() {
        return LocalDate.of(ThreadLocalRandom.current().nextInt(2200, 9000), 12, 26);
    }

    private MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete, String role) {
        return requete.header("X-Telesoin-Utilisateur", exploitant).header("X-Telesoin-Etablissement", "SQ-CN")
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }
}
