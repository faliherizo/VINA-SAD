package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.IThrowableProxy;
import ch.qos.logback.core.read.ListAppender;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Devis 16.13 et 16.15 (lot 11, ADR-0031), sur la vraie base et à travers HTTP : un parcours qui
 * manipule une identité, un NAM et une consigne de sécurité.
 *
 * <ul>
 *   <li>le <strong>journal technique</strong>, capturé pendant tout le parcours au niveau de
 *       production, ne contient ni le NAM, ni le nom, ni le texte clinique — pas même lorsqu'une
 *       requête est refusée ou qu'une authentification échoue;</li>
 *   <li>le <strong>journal d'utilisation</strong> de l'établissement, lui, a reçu une trace de chaque
 *       lecture : registre, fiche, consignes.</li>
 * </ul>
 */
@AutoConfigureMockMvc
@DisplayName("Journaux techniques sans renseignement de santé, lectures journalisées (devis 16.13, 16.15)")
class JournauxTechniquesSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Pattern MOTIF_DE_NAM = Pattern.compile("[A-Z]{4}\\s?\\d{4}\\s?\\d{4}");

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    private final Logger racine = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
    private final ListAppender<ILoggingEvent> capture = new ListAppender<>();

    @BeforeEach
    void capturer() {
        capture.start();
        racine.addAppender(capture);
    }

    @AfterEach
    void relacher() {
        racine.detachAppender(capture);
    }

    private static MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete,
                                                   IdentifiantEtablissement etablissement, String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    /* Un NAM valide propre à l'essai : le chiffre de contrôle se cherche, il ne se recopie pas. */
    private static String nam() {
        String debut = "JOUR5106%02d%d".formatted(1 + (int) (System.nanoTime() % 28), System.nanoTime() % 10);
        return IntStream.rangeClosed(0, 9).mapToObj(chiffre -> debut + chiffre)
                .filter(NumeroAssuranceMaladie::estValide)
                .findFirst().orElseThrow();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        return JSON.readTree(mvc.perform(requete).andExpect(status().is2xxSuccessful()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private String valeur(IdentifiantEtablissement etablissement, String type, String code) throws Exception {
        for (JsonNode valeur : lire(en(get("/api/referentiels/" + type), etablissement, "ROLE_TS_INTERVENANT"))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    /** Le journal technique, au niveau de production (INFO et au-delà), causes comprises. */
    private String journalTechnique() {
        StringBuilder texte = new StringBuilder();
        for (ILoggingEvent evenement : List.copyOf(capture.list)) {
            if (!evenement.getLevel().isGreaterOrEqual(Level.INFO)) {
                continue;
            }
            texte.append(evenement.getFormattedMessage()).append('\n');
            for (IThrowableProxy cause = evenement.getThrowableProxy(); cause != null; cause = cause.getCause()) {
                texte.append(cause.getMessage()).append('\n');
            }
        }
        return texte.toString();
    }

    @Test
    @DisplayName("un parcours sur un dossier ne laisse au journal technique ni NAM, ni nom, ni texte clinique")
    void parcoursSansFuite() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String nam = nam();
        String nom = "Bérubé-Lindqvist";
        String prenom = "Évangéline";
        String marqueur = "MARQUEUR-SANTE-" + UUID.randomUUID();

        String usager = lire(en(post("/api/registre-usagers"), ici, "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam, "nom", nom, "prenom", prenom,
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148")))).get("identifiant").asString();
        String categorie = valeur(ici, "categorie-de-consigne-de-securite", "INTERVENTION_A_DEUX");
        lire(en(post("/api/registre-usagers/{id}/consignes-de-securite", usager), ici, "ROLE_TS_INTERVENANT")
                .content(JSON.writeValueAsString(Map.of("categorie", categorie, "texte", marqueur,
                        "debut", LocalDate.now(ZoneId.of("America/Toronto")).toString()))));

        lire(en(get("/api/registre-usagers").param("terme", nam), ici, "ROLE_TS_INTERVENANT"));
        lire(en(get("/api/registre-usagers/{id}", usager), ici, "ROLE_TS_INTERVENANT"));
        lire(en(get("/api/registre-usagers/{id}/consignes-de-securite", usager), ici, "ROLE_TS_INTERVENANT"));
        lire(en(get("/api/registre-usagers/{id}/fiche", usager), ici, "ROLE_TS_INTERVENANT"));
        lire(en(get("/api/registre-usagers/dossier-clinique").param("terme", nom), ici, "ROLE_TS_INSCRIPTION"));
        mvc.perform(en(get("/api/registre-usagers/dossier-clinique/{nam}/comparaison", nam), ici,
                "ROLE_TS_INSCRIPTION"));

        // Les chemins d'erreur : une saisie refusée, un accès refusé, une authentification refusée.
        mvc.perform(en(post("/api/registre-usagers"), ici, "ROLE_TS_INSCRIPTION")
                        .content(JSON.writeValueAsString(Map.of("nam", nam, "nom", nom, "prenom", prenom,
                                "dateDeNaissance", "pas-une-date"))))
                .andExpect(status().is4xxClientError());
        String namInvalide = IntStream.rangeClosed(0, 9).mapToObj(chiffre -> nam.substring(0, 11) + chiffre)
                .filter(candidat -> !NumeroAssuranceMaladie.estValide(candidat)).findFirst().orElseThrow();
        mvc.perform(en(post("/api/registre-usagers"), ici, "ROLE_TS_INSCRIPTION")
                        .content(JSON.writeValueAsString(Map.of("nam", namInvalide, "nom", nom, "prenom", prenom,
                                "dateDeNaissance", "1948-03-12"))))
                .andExpect(status().is4xxClientError());
        mvc.perform(en(get("/api/registre-usagers/{id}/consignes-de-securite", usager), ici, "ROLE_TS_PARC"))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/session").contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("identifiant", nam, "motDePasse", marqueur))))
                .andExpect(status().is4xxClientError());

        String journal = journalTechnique();
        assertThat(journal).doesNotContain(nam, namInvalide, nom, prenom, marqueur, "418-555-0148")
                .doesNotContainPattern(MOTIF_DE_NAM);
    }

    @Test
    @DisplayName("chaque lecture du parcours laisse sa trace au journal de l'établissement, l'usager nommé")
    void lecturesJournalisees() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String usager = lire(en(post("/api/registre-usagers"), ici, "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Roy", "prenom", "Anne",
                        "dateDeNaissance", "1948-03-12")))).get("identifiant").asString();

        lire(en(get("/api/registre-usagers/{id}", usager), ici, "ROLE_TS_INTERVENANT"));
        lire(en(get("/api/registre-usagers/{id}/consignes-de-securite", usager), ici, "ROLE_TS_INTERVENANT"));
        lire(en(get("/api/registre-usagers/{id}/fiche", usager), ici, "ROLE_TS_INTERVENANT"));
        mvc.perform(en(get("/api/registre-usagers/{id}/consignes-de-securite", usager), ici, "ROLE_TS_PARC"))
                .andExpect(status().isForbidden());

        List<Map<String, Object>> traces = jdbc.queryForList("select acte, usager_id, reussi, auteur "
                + "from journal_utilisation where etablissement = ? and usager_id = ?", ici.code(), UUID.fromString(usager));
        assertThat(traces).extracting(trace -> trace.get("acte") + "|" + trace.get("reussi") + "|" + trace.get("auteur"))
                .contains("CONSULTER_LE_REGISTRE_DES_USAGERS|true|essai.role_ts_intervenant",
                        "CONSULTER_LES_CONSIGNES_DE_SECURITE|true|essai.role_ts_intervenant",
                        "CONSULTER_LA_FICHE_USAGER|true|essai.role_ts_intervenant",
                        "CONSULTER_LES_CONSIGNES_DE_SECURITE|false|essai.role_ts_parc");
    }
}
