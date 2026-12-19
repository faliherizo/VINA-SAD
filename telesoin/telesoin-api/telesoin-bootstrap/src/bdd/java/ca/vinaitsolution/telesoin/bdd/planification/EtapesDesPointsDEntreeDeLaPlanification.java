package ca.vinaitsolution.telesoin.bdd.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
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
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée de la planification et de l'agenda » (US-405, CE-01 à CE-40).
 *
 * <p>Les requêtes portent l'identité par les en-têtes du profil {@code test-postgres}, comme les essais
 * {@code *SurPostgresTest} : la chaîne de sécurité, les permissions et le cloisonnement sont ceux de
 * l'application. Les adresses citent des repères — {@code {equipe}}, {@code {occurrence}}, {@code {jour}},
 * {@code {lendemain}}, {@code {permis}}, {@code {inconnue}} — que ces étapes remplacent.
 */
public class EtapesDesPointsDEntreeDeLaPlanification {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String INTERVENANTE = "essai.role_ts_intervenant";
    private static final String PILOTE = "essai.role_ts_pilotage";
    private static final Map<String, String[]> ACTEURS = Map.of(
            "le pilotage", new String[]{PILOTE, "ROLE_TS_PILOTAGE"},
            "l'intervenante", new String[]{INTERVENANTE, "ROLE_TS_INTERVENANT"},
            "l'inscription", new String[]{"essai.role_ts_inscription", "ROLE_TS_INSCRIPTION"});

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final Map<String, String> reperes = new HashMap<>();
    private IdentifiantEtablissement ici;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDeLaPlanification(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                                   DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf avec l'équipe de soutien à domicile pour la planification")
    public void etablissementNeuf() throws Exception {
        ici = etablissements.nouveau();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        for (String membre : List.of(INTERVENANTE, "essai.inf.b")) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        LocalDate jour = LocalDate.now(ZoneId.of("America/Toronto")).plusDays(7);
        reperes.put("{equipe}", equipe.toString());
        reperes.put("{jour}", jour.toString());
        reperes.put("{lendemain}", jour.plusDays(1).toString());
        reperes.put("{inconnue}", UUID.randomUUID().toString());
        reperes.put("{permis}", valeur("competence", "PERMIS_DE_CONDUIRE"));
    }

    @Quand("{acteur} planifie une rencontre pour l'équipe")
    public void planifie(String[] acteur) throws Exception {
        executer(comme(post("/api/planification/interventions"), ici, acteur).content(rencontre(Map.of())));
    }

    @Quand("le pilotage planifie une rencontre au premier jour illisible")
    public void premierJourIllisible() throws Exception {
        executer(comme(post("/api/planification/interventions"), ici, ACTEURS.get("le pilotage"))
                .content(rencontre(Map.of("premierJour", "pas-une-date"))));
    }

    @Quand("le pilotage planifie une rencontre pour une équipe inconnue")
    public void equipeInconnue() throws Exception {
        executer(comme(post("/api/planification/interventions"), ici, ACTEURS.get("le pilotage"))
                .content(rencontre(Map.of("equipe", UUID.randomUUID().toString()))));
    }

    @Quand("le pilotage planifie une rencontre sans fenêtre horaire")
    public void sansFenetre() throws Exception {
        Map<String, Object> sans = new HashMap<>();
        sans.put("fenetreDebut", null);
        executer(comme(post("/api/planification/interventions"), ici, ACTEURS.get("le pilotage"))
                .content(rencontre(sans)));
    }

    @Etantdonné("une rencontre planifiée pour l'équipe")
    public void rencontrePlanifiee() throws Exception {
        planifierPourLeScenario(Map.of());
    }

    @Etantdonné("une rencontre planifiée pour l'équipe qui requiert le permis de conduire")
    public void rencontreAvecPermis() throws Exception {
        planifierPourLeScenario(Map.of("competences", List.of(reperes.get("{permis}"))));
    }

    private void planifierPourLeScenario(Map<String, Object> variantes) throws Exception {
        JsonNode planifiee = lire(comme(post("/api/planification/interventions"), ici, ACTEURS.get("le pilotage"))
                .content(rencontre(variantes)));
        reperes.put("{occurrence}", planifiee.get("occurrences").get(0).get("identifiant").asString());
    }

    @Etantdonné("l'occurrence est assignée à l'intervenante")
    public void assigneeALIntervenante() throws Exception {
        lire(comme(post(remplacer("/api/planification/occurrences/{occurrence}/assignation")), ici,
                ACTEURS.get("le pilotage")).content(JSON.writeValueAsString(Map.of("intervenants",
                List.of(INTERVENANTE), "motifDAcceptation", "Horaire non saisi"))));
    }

    @Etantdonné("l'occurrence a été annulée")
    public void annulee() throws Exception {
        lire(comme(post(remplacer("/api/planification/occurrences/{occurrence}/annulation")), ici,
                ACTEURS.get("le pilotage")).content("{\"motif\":\"Reportée\"}"));
    }

    @Etantdonné("le permis de conduire reconnu à {string}")
    public void permisReconnu(String intervenant) throws Exception {
        lire(comme(post("/api/planification/intervenants/" + intervenant + "/competences"), ici,
                ACTEURS.get("le pilotage")).content("{\"competence\":\"" + reperes.get("{permis}") + "\"}"));
    }

    @Quand("{acteur} appelle {word} {string}")
    public void appelle(String[] acteur, String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, acteur));
    }

    @Quand("{acteur} appelle {word} {string} avec {string}")
    public void appelleAvec(String[] acteur, String verbe, String adresse, String corps) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, acteur).content(remplacer(corps)));
    }

    @Quand("le pilotage d'un autre établissement appelle {word} {string}")
    public void autreEtablissement(String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), etablissements.nouveau(), ACTEURS.get("le pilotage")));
    }

    @Alors("la planification répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("la réponse de la planification contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).contains(texte);
    }

    @Alors("la réponse de la planification ne contient pas {string}")
    public void neContientPas(String texte) throws Exception {
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).doesNotContain(texte);
    }

    @io.cucumber.java.ParameterType("le pilotage|l'intervenante|l'inscription")
    public String[] acteur(String nom) {
        return ACTEURS.get(nom);
    }

    /** Une rencontre interprofessionnelle sans usager, dans une semaine, de 10 h à 11 h. */
    private String rencontre(Map<String, Object> variantes) throws Exception {
        Map<String, Object> commande = new HashMap<>(Map.of("equipe", reperes.get("{equipe}"),
                "service", valeur("service-offert", "SOINS_INFIRMIERS"),
                "mode", valeur("mode-d-intervention", "RENCONTRE_INTERPROFESSIONNELLE"),
                "priorite", valeur("priorite-d-intervention", "REGULIERE"), "lieu", "CLSC, salle 2",
                "dureeMinutes", 60, "fenetreDebut", "10:00", "fenetreFin", "11:00",
                "premierJour", reperes.get("{jour}")));
        commande.putAll(variantes);
        return JSON.writeValueAsString(commande);
    }

    private String remplacer(String texte) {
        String resultat = texte;
        for (Map.Entry<String, String> repere : reperes.entrySet()) {
            resultat = resultat.replace(repere.getKey(), repere.getValue());
        }
        return resultat;
    }

    private static MockHttpServletRequestBuilder requete(String verbe, String adresse) {
        return switch (verbe) {
            case "GET" -> get(adresse);
            case "POST" -> post(adresse);
            case "DELETE" -> delete(adresse);
            default -> throw new IllegalArgumentException("Verbe non prévu : " + verbe);
        };
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        MockHttpServletResponse lue = mvc.perform(requete).andReturn().getResponse();
        assertThat(lue.getStatus()).as("lecture préparatoire : " + lue.getContentAsString(StandardCharsets.UTF_8))
                .isBetween(200, 299);
        return JSON.readTree(lue.getContentAsString(StandardCharsets.UTF_8));
    }

    private String valeur(String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), ici, ACTEURS.get("le pilotage")))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String[] acteur) {
        return requete.header("X-Telesoin-Utilisateur", acteur[0])
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", acteur[1])
                .contentType(MediaType.APPLICATION_JSON);
    }
}
