package ca.vinaitsolution.telesoin.bdd.servicerendu;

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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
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
 * Étapes de « Points d'entrée des services rendus » (US-422, CE-01 à CE-16).
 *
 * <p>Les requêtes portent l'identité par les en-têtes du profil {@code test-postgres}, comme les essais
 * {@code *SurPostgresTest}. La visite d'hier, de 9 h à 10 h à Toronto, est écrite en base comme la
 * planification l'aurait fait (lot E2) : la planification refuse un premier jour passé. Les adresses citent
 * des repères — {@code {occurrence}}, {@code {equipe}}, {@code {hier}}, {@code {service}}… — que ces étapes
 * remplacent; les acteurs sont ceux du type de paramètre {@code {acteur}} des étapes de la planification.
 */
public class EtapesDesPointsDEntreeDesServicesRendus {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final String INTERVENANTE = "essai.role_ts_intervenant";
    private static final String PILOTE = "essai.role_ts_pilotage";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final Map<String, String> reperes = new HashMap<>();
    private IdentifiantEtablissement ici;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDesServicesRendus(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                                   DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où la visite d'hier est assignée à l'intervenante")
    public void visiteDHier() throws Exception {
        ici = etablissements.nouveau();
        String code = ici.code();
        UUID equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, code);
        for (String membre : List.of(INTERVENANTE, PILOTE)) {
            jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, membre);
        }
        LocalDate hier = LocalDate.now(TORONTO).minusDays(1);
        LocalDateTime debut = LocalDateTime.ofInstant(hier.atTime(9, 0).atZone(TORONTO).toInstant(), ZoneOffset.UTC);
        UUID soins = UUID.fromString(valeur("service-offert", "SOINS_INFIRMIERS"));
        UUID intervention = UUID.randomUUID();
        jdbc.update("insert into intervention_planifiee (identifiant, etablissement, equipe_id, usager_id, "
                + "service_valeur_id, mode_valeur_id, priorite_valeur_id, lieu, duree_minutes, fenetre_debut, "
                + "fenetre_fin, premier_jour, creee_par, creee_a) values (?, ?, ?, null, ?, ?, ?, 'CLSC', 60, '09:00', "
                + "'10:00', ?, ?, ?)", intervention, code, equipe, soins,
                UUID.fromString(valeur("mode-d-intervention", "COORDINATION")),
                UUID.fromString(valeur("priorite-d-intervention", "REGULIERE")), hier, PILOTE, debut.minusDays(7));
        UUID occurrence = UUID.randomUUID();
        jdbc.update("insert into occurrence_intervention (identifiant, intervention_id, etablissement, equipe_id, "
                + "usager_id, jour, debut, fin, deplacee) values (?, ?, ?, ?, null, ?, ?, ?, false)", occurrence,
                intervention, code, equipe, hier, debut, debut.plusHours(1));
        jdbc.update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, usager_id, "
                + "intervenant, assigne_par, assigne_a) values (?, ?, ?, null, ?, ?, ?)", UUID.randomUUID(), occurrence,
                code, INTERVENANTE, PILOTE, debut.minusDays(1));
        reperes.put("{occurrence}", occurrence.toString());
        reperes.put("{equipe}", equipe.toString());
        reperes.put("{hier}", hier.toString());
        reperes.put("{inconnue}", UUID.randomUUID().toString());
        reperes.put("{realise}", valeur("statut-de-realisation", "REALISE"));
        reperes.put("{non-realise}", valeur("statut-de-realisation", "NON_REALISE"));
        reperes.put("{absent}", valeur("motif-de-non-realisation", "USAGER_ABSENT"));
    }

    @Etantdonné("la visite d'hier confirmée réalisée par l'intervenante")
    public void confirmee() throws Exception {
        executer(comme(post(remplacer("/api/services-rendus/occurrences/{occurrence}")), ici,
                new String[]{INTERVENANTE, "ROLE_TS_INTERVENANT"}).content(remplacer("{\"mode\":\"PAR_L_INTERVENANT\","
                + "\"statut\":\"{realise}\",\"debut\":\"{hier}T09:00\",\"fin\":\"{hier}T09:50\"}")));
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(201);
        JsonNode vue = JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
        reperes.put("{service}", vue.get("serviceRendu").get("identifiant").asString());
    }

    @Quand("{acteur} appelle les services rendus en {word} {string}")
    public void appelle(String[] acteur, String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, acteur));
    }

    @Quand("{acteur} appelle les services rendus en {word} {string} avec {string}")
    public void appelleAvec(String[] acteur, String verbe, String adresse, String corps) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), ici, acteur).content(remplacer(corps)));
    }

    @Quand("le pilotage d'un autre établissement appelle les services rendus en {word} {string}")
    public void autreEtablissement(String verbe, String adresse) throws Exception {
        executer(comme(requete(verbe, remplacer(adresse)), etablissements.nouveau(),
                new String[]{PILOTE, "ROLE_TS_PILOTAGE"}));
    }

    @Alors("les services rendus répondent {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("la réponse des services rendus contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).contains(texte);
    }

    private String valeur(String type, String code) throws Exception {
        executer(comme(get("/api/referentiels/" + type), ici, new String[]{PILOTE, "ROLE_TS_PILOTAGE"}));
        for (JsonNode valeur : JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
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
            default -> throw new IllegalArgumentException("Verbe non prévu : " + verbe);
        };
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String[] acteur) {
        return requete.header("X-Telesoin-Utilisateur", acteur[0])
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", acteur[1])
                .contentType(MediaType.APPLICATION_JSON);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }
}
