package ca.vinaitsolution.telesoin.bdd.billetterie;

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
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée de la billetterie du soutien » (US-457, CE-01 à CE-09; ADR-0105), dans l'application
 * démarrée sur PostgreSQL : l'identité passe par les en-têtes du profil {@code test-postgres}; le jeton d'Alertmanager
 * est celui des essais.
 */
public class EtapesDesPointsDEntreeDeLaBilletterie {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String SOUTIEN = "soutien.bdd";
    private static final String JETON = "jeton-d-alertmanager-d-essai";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private String demande;
    private String empreinte;
    private String debut;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDeLaBilletterie(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                                 DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf pour la billetterie")
    public void etablissementNeuf() {
        ici = etablissements.nouveau();
    }

    @Quand("l'intervenante {string} ouvre une demande {string}")
    public void ouvre(String qui, String objet) throws Exception {
        executer(identite(post("/api/soutien/demandes"), qui, ici, "ROLE_TS_INTERVENANT").content("""
                {"categorie": "ANOMALIE", "objet": "%s", "description": "L'agenda ne s'affiche plus.",
                 "graviteDeclaree": "P3"}""".formatted(objet)));
    }

    @Etantdonné("l'intervenante {string} a ouvert une demande")
    public void aOuvert(String qui) throws Exception {
        ouvre(qui, "Agenda vide");
        statut(201);
        demande = corps().get("identifiant").asString();
    }

    @Quand("un usager ouvre une demande")
    public void usager() throws Exception {
        executer(identite(post("/api/soutien/demandes"), "usager.bdd", ici, "ROLE_TS_USAGER").content("""
                {"categorie": "UTILISATION", "objet": "Question", "description": "Comment ?",
                 "graviteDeclaree": "P4"}"""));
    }

    @Quand("une intervenante d'un autre établissement cherche la demande de soutien")
    public void autreEtablissement() throws Exception {
        executer(identite(get("/api/soutien/demandes/" + demande), "louise.bdd", etablissements.nouveau(),
                "ROLE_TS_INTERVENANT"));
    }

    @Quand("le soutien trouve la demande dans sa file")
    public void file() throws Exception {
        executer(identite(get("/api/exploitation/billetterie"), SOUTIEN, ici, "ROLE_TS_SUPER_ADMIN"));
        statut(200);
        assertThat(corps().findValuesAsString("identifiant")).contains(demande);
    }

    @Quand("^le soutien fait \"([a-z-]+)\" avec (\\{.*\\})$")
    public void soutienFait(String geste, String json) throws Exception {
        executer(identite(post("/api/exploitation/billetterie/" + demande + "/" + geste), SOUTIEN, ici,
                "ROLE_TS_SUPER_ADMIN").content(json));
    }

    @Quand("^l'intervenante \"([a-z.]+)\" fait \"([a-z-]+)\" avec (\\{.*\\})$")
    public void demandeuseFait(String qui, String geste, String json) throws Exception {
        statut(200);
        executer(identite(post("/api/soutien/demandes/" + demande + "/" + geste), qui, ici, "ROLE_TS_INTERVENANT")
                .content(json));
    }

    @Quand("l'administration de l'établissement lit la file du soutien")
    public void administration() throws Exception {
        executer(identite(get("/api/exploitation/billetterie"), "admin.bdd", ici, "ROLE_TS_ADMINISTRATION"));
    }

    @Quand("Alertmanager notifie une alerte {string} propre au scénario")
    public void alerte(String gravite) throws Exception {
        empreinte = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        debut = Instant.now().truncatedTo(ChronoUnit.SECONDS).minusSeconds(600).toString();
        notifier(gravite, "firing", "0001-01-01T00:00:00Z");
    }

    @Quand("Alertmanager notifie la résolution de l'alerte")
    public void resolution() throws Exception {
        notifier("P1", "resolved", Instant.now().truncatedTo(ChronoUnit.SECONDS).toString());
    }

    private void notifier(String gravite, String etat, String fin) throws Exception {
        executer(post("/api/supervision/alertmanager").contentType(MediaType.APPLICATION_JSON)
                .header("Authorization", "Bearer " + JETON).content("""
                        {"version": "4", "groupKey": "{}", "status": "%s", "receiver": "telesoin",
                         "groupLabels": {}, "commonLabels": {}, "commonAnnotations": {}, "externalURL": "http://am",
                         "alerts": [{"status": "%s", "labels": {"alertname": "TelesoinEssai%s", "gravite": "%s"},
                          "annotations": {"resume": "Essai de la billetterie."}, "startsAt": "%s", "endsAt": "%s",
                          "fingerprint": "%s"}]}""".formatted(etat, etat, empreinte, gravite, debut, fin, empreinte)));
        statut(200);
    }

    @Quand("le soutien lit le rapport de {string}")
    public void rapport(String mois) throws Exception {
        executer(identite(get("/api/exploitation/billetterie/rapport").param("mois", mois), SOUTIEN, ici,
                "ROLE_TS_SUPER_ADMIN"));
    }

    @Alors("la billetterie répond {int}")
    public void statut(int attendu) {
        assertThat(reponse.getStatus()).as(corpsBrut()).isEqualTo(attendu);
    }

    @Alors("la demande porte un numéro de référence, à l'état {string}, avec son échéance de prise en charge")
    public void numero(String etat) throws Exception {
        JsonNode vue = corps();
        assertThat(vue.get("numero").asString()).matches("SOU-\\d{4}-\\d{6}");
        assertThat(vue.get("etat").asString()).isEqualTo(etat);
        assertThat(vue.get("priseEnCharge").get("limite").asString()).isNotBlank();
        demande = vue.get("identifiant").asString();
    }

    @Alors("l'intervenante {string} retrouve la demande dans sa liste")
    public void liste(String qui) throws Exception {
        executer(identite(get("/api/soutien/demandes"), qui, ici, "ROLE_TS_INTERVENANT"));
        statut(200);
        assertThat(corps().findValuesAsString("identifiant")).contains(demande);
    }

    @Alors("la demande est à l'état {string}, sans la note interne pour la demandeuse")
    public void etatFinal(String etat) throws Exception {
        assertThat(corps().get("etat").asString()).isEqualTo(etat);
        executer(identite(get("/api/soutien/demandes/" + demande), "louise.bdd", ici, "ROLE_TS_INTERVENANT"));
        statut(200);
        assertThat(corps().findValuesAsString("texte")).contains("Toujours vide.").doesNotContain("Piste interne.");
        executer(identite(get("/api/exploitation/billetterie/" + demande), SOUTIEN, ici, "ROLE_TS_SUPER_ADMIN"));
        statut(200);
        assertThat(corps().findValuesAsString("texte")).contains("Piste interne.");
    }

    @Alors("la base compte {int} faits pour la demande")
    public void enBase(int nombre) {
        assertThat(jdbc.queryForObject("select count(*) from evenement_de_billet where billet = ?", Integer.class,
                UUID.fromString(demande))).isEqualTo(nombre);
    }

    @Alors("la file du soutien contient une demande de la supervision pour l'alerte, priorité {string}, "
            + "rétablissement noté")
    public void demandeDeLaSupervision(String priorite) throws Exception {
        executer(identite(get("/api/exploitation/billetterie"), SOUTIEN, ici, "ROLE_TS_SUPER_ADMIN"));
        statut(200);
        JsonNode trouvee = null;
        for (JsonNode vue : corps()) {
            if (vue.has("incident") && vue.get("incident").get("empreinte").asString().equals(empreinte)) {
                trouvee = vue;
            }
        }
        assertThat(trouvee).as(corpsBrut()).isNotNull();
        assertThat(trouvee.get("priorite").asString()).isEqualTo(priorite);
        assertThat(trouvee.has("etablissement")).isFalse();
        assertThat(trouvee.get("incident").get("retabliA").asString()).isNotBlank();
    }

    @Alors("le rapport donne la cible de résolution {string} {string}")
    public void cible(String priorite, String enClair) throws Exception {
        JsonNode cibles = corps().get("cibles");
        boolean trouvee = false;
        for (JsonNode cible : cibles) {
            trouvee |= cible.get("priorite").asString().equals(priorite)
                    && cible.get("resolution").asString().equals(enClair);
        }
        assertThat(trouvee).as(cibles.toString()).isTrue();
    }

    private static MockHttpServletRequestBuilder identite(MockHttpServletRequestBuilder requete, String utilisateur,
                                                          IdentifiantEtablissement etablissement, String role) {
        return requete.contentType(MediaType.APPLICATION_JSON).header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code()).header("X-Telesoin-Roles", role);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode corps() throws Exception {
        return JSON.readTree(corpsBrut());
    }

    private String corpsBrut() {
        try {
            return reponse.getContentAsString(StandardCharsets.UTF_8);
        } catch (java.io.UnsupportedEncodingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
