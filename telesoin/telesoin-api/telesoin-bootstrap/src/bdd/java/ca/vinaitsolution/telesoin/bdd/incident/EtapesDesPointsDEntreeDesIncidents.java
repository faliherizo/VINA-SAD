package ca.vinaitsolution.telesoin.bdd.incident;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée du registre des incidents d'exploitation » (US-451, CE-01 à CE-09; ADR-0100), dans
 * l'application démarrée sur PostgreSQL. Le jeton d'Alertmanager est celui des essais
 * ({@code src/test/resources/config/application.properties}).
 */
public class EtapesDesPointsDEntreeDesIncidents {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String JETON = "jeton-d-alertmanager-d-essai";
    private static final String RECEPTEUR = "/api/supervision/alertmanager";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private String empreinte;
    private String alerte;
    private String gravite;
    private String debut;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDesIncidents(MockMvc mvc, JdbcTemplate jdbc) {
        this.mvc = mvc;
        this.jdbc = jdbc;
    }

    @Etantdonné("une alerte {string} propre au scénario, déclenchée le {string}")
    public void alerte(String graviteVoulue, String debutVoulu) {
        empreinte = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        alerte = "TelesoinEssai" + empreinte;
        gravite = graviteVoulue;
        debut = debutVoulu;
    }

    @Etantdonné("Alertmanager a notifié l'alerte avec son jeton")
    public void aNotifie() throws Exception {
        notifie();
        assertThat(reponse.getStatus()).isEqualTo(200);
    }

    @Quand("Alertmanager notifie l'alerte avec son jeton")
    public void notifie() throws Exception {
        executer(recepteur(JETON).content(notification("4", alerteJson("firing"))));
    }

    @Quand("Alertmanager notifie l'alerte et une alerte d'état {string} avec son jeton")
    public void notifieAvecUneAutre(String etat) throws Exception {
        executer(recepteur(JETON).content(notification("4", alerteJson("firing") + "," + alerteJson(etat)
                .replace(empreinte, "ab" + empreinte.substring(2)))));
    }

    @Quand("l'alerte est notifiée sans jeton")
    public void sansJeton() throws Exception {
        executer(recepteur(null).content(notification("4", alerteJson("firing"))));
    }

    @Quand("l'alerte est notifiée avec le jeton du collecteur de métriques")
    public void jetonDesMetriques() throws Exception {
        executer(recepteur("jeton-de-metriques-quelconque").content(notification("4", alerteJson("firing"))));
    }

    @Quand("Alertmanager notifie l'alerte au format {string} avec son jeton")
    public void autreFormat(String version) throws Exception {
        executer(recepteur(JETON).content(notification(version, alerteJson("firing"))));
    }

    @Quand("l'exploitation lit les incidents de {string}")
    public void exploitationLit(String mois) throws Exception {
        executer(identite(get("/api/exploitation/incidents").param("mois", mois), "exploitation.bdd",
                IdentifiantEtablissement.capitaleNationale(), "ROLE_TS_SUPER_ADMIN"));
    }

    @Quand("l'administration d'un établissement lit les incidents de {string}")
    public void administrationLit(String mois) throws Exception {
        executer(identite(get("/api/exploitation/incidents").param("mois", mois), "admin.bdd",
                IdentifiantEtablissement.capitaleNationale(), "ROLE_TS_ADMINISTRATION"));
    }

    @Alors("la supervision reçoit la réponse {int}")
    public void statut(int attendu) {
        assertThat(reponse.getStatus()).as(corpsBrut()).isEqualTo(attendu);
    }

    @Alors("la réception compte {int} consignée, {int} déjà connue et {int} écartée")
    public void reception(int consignees, int connues, int ecartees) throws Exception {
        JsonNode corps = JSON.readTree(corpsBrut());
        assertThat(corps.get("consignees").asInt()).isEqualTo(consignees);
        assertThat(corps.get("dejaConnues").asInt()).isEqualTo(connues);
        assertThat(corps.get("ecartees").asInt()).isEqualTo(ecartees);
    }

    @Alors("le registre en base compte {int} signal de l'alerte")
    public void enBase(int nombre) {
        assertThat(jdbc.queryForObject("select count(*) from signal_d_alerte where empreinte = ?", Integer.class,
                empreinte)).isEqualTo(nombre);
    }

    @Alors("le rapport contient l'alerte en cours, de gravité {string}")
    public void rapportContient(String graviteAttendue) throws Exception {
        JsonNode incidents = JSON.readTree(corpsBrut()).get("incidents");
        assertThat(incidents.findValuesAsString("alerte")).contains(alerte);
        for (JsonNode incident : incidents) {
            if (incident.get("alerte").asString().equals(alerte)) {
                assertThat(incident.get("gravite").asString()).isEqualTo(graviteAttendue);
                // Une valeur absente est omise de la réponse (inclusion « non nulle » de l'API).
                assertThat(incident.has("retabliA")).isFalse();
                assertThat(incident.get("empreinte").asString()).isEqualTo(empreinte);
            }
        }
    }

    @Alors("le rapport dit sa source {string}")
    public void source(String source) throws Exception {
        assertThat(JSON.readTree(corpsBrut()).get("source").asString()).contains(source);
    }

    private String alerteJson(String etat) {
        return """
                {"status": "%s", "labels": {"alertname": "%s", "gravite": "%s", "instance": "api-1:8080"},
                 "annotations": {"resume": "Essai du récepteur."}, "startsAt": "%s",
                 "endsAt": "0001-01-01T00:00:00Z", "fingerprint": "%s"}""".formatted(etat, alerte, gravite, debut,
                empreinte);
    }

    private static String notification(String version, String alertes) {
        return """
                {"version": "%s", "groupKey": "{}:{alertname=\\"essai\\"}", "status": "firing", "receiver": "telesoin",
                 "groupLabels": {}, "commonLabels": {}, "commonAnnotations": {}, "externalURL": "http://alertmanager",
                 "alerts": [%s]}""".formatted(version, alertes);
    }

    private static MockHttpServletRequestBuilder recepteur(String jeton) {
        MockHttpServletRequestBuilder requete = post(RECEPTEUR).contentType(MediaType.APPLICATION_JSON);
        return jeton == null ? requete : requete.header("Authorization", "Bearer " + jeton);
    }

    private static MockHttpServletRequestBuilder identite(MockHttpServletRequestBuilder requete, String utilisateur,
                                                          IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code()).header("X-Telesoin-Roles", role);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private String corpsBrut() {
        try {
            return reponse.getContentAsString(StandardCharsets.UTF_8);
        } catch (java.io.UnsupportedEncodingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
