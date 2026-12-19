package ca.vinaitsolution.telesoin.bdd.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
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
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée du milieu de vie et du lieu d'intervention par défaut » (US-558, CE-01 à CE-11). Les
 * requêtes portent l'identité par les en-têtes du profil {@code test-postgres} : chaîne de sécurité, permissions et
 * cloisonnement sont ceux de l'application.
 */
public class EtapesDesPointsDEntreeDuMilieuDeVie {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String[] INTERVENANTE = {"essai.role_ts_intervenant", "ROLE_TS_INTERVENANT"};
    private static final String[] PILOTE = {"essai.role_ts_pilotage", "ROLE_TS_PILOTAGE"};

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private UUID usagere;
    private UUID equipe;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDuMilieuDeVie(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                               DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où l'usagère est inscrite")
    public void etablissementNeuf() {
        ici = etablissements.nouveau();
        usagere = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, creee_a, "
                        + "creee_par) values (?, ?, ?, 'Tremblay', 'Louise', ?, 'SAISIE_MANUELLE', ?, 'essai.bdd')",
                usagere, ici.code(), nam(), Date.valueOf(LocalDate.of(1948, 3, 12)), Timestamp.from(Instant.now()));
        equipe = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', 'Soutien à domicile', true)", equipe, ici.code());
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", equipe, PILOTE[0]);
    }

    @Etantdonné("le milieu {string} déclaré au {string}")
    public void declare(String type, String adresse) throws Exception {
        declarer(INTERVENANTE, type, adresse, aujourdHui().minusMonths(1).toString());
        statut(201);
    }

    @Quand("l'intervenante déclare le milieu {string} au {string}")
    public void intervenanteDeclare(String type, String adresse) throws Exception {
        declarer(INTERVENANTE, type, adresse, aujourdHui().minusMonths(1).toString());
    }

    @Quand("l'intervenante déclare le milieu {string} au {string} depuis {string}")
    public void intervenanteDeclareDepuis(String type, String adresse, String depuis) throws Exception {
        declarer(INTERVENANTE, type, adresse, depuis);
    }

    @Quand("le pilotage déclare le milieu {string} au {string}")
    public void piloteDeclare(String type, String adresse) throws Exception {
        declarer(PILOTE, type, adresse, aujourdHui().toString());
    }

    @Quand("le pilotage lit le milieu de vie")
    public void lire() throws Exception {
        executer(comme(get(milieux(usagere)), ici, PILOTE));
    }

    @Quand("le pilotage lit le milieu de vie d'un usager inconnu")
    public void lireInconnu() throws Exception {
        executer(comme(get(milieux(UUID.randomUUID())), ici, PILOTE));
    }

    @Quand("le pilotage lit le lieu par défaut de l'usagère")
    public void lieuParDefaut() throws Exception {
        executer(comme(get(lieu()), ici, PILOTE));
    }

    @Quand("le pilotage lit le lieu par défaut de l'usagère au jour {string}")
    public void lieuParDefautAuJour(String jour) throws Exception {
        executer(comme(get(lieu() + "?jour=" + jour), ici, PILOTE));
    }

    @Quand("l'intervenante lit le lieu par défaut de l'usagère")
    public void lieuParLIntervenante() throws Exception {
        executer(comme(get(lieu()), ici, INTERVENANTE));
    }

    @Quand("le pilotage d'un autre établissement lit le lieu par défaut de l'usagère")
    public void lieuAilleurs() throws Exception {
        executer(comme(get(lieu()), etablissements.nouveau(), PILOTE));
    }

    @Quand("le pilotage planifie une visite à l'usagère sans lieu")
    public void planifierSansLieu() throws Exception {
        Map<String, Object> commande = new HashMap<>(Map.of("equipe", equipe.toString(), "usager", usagere.toString(),
                "service", valeur("service-offert", "SOINS_INFIRMIERS"),
                "mode", valeur("mode-d-intervention", "VISITE_A_DOMICILE"),
                "priorite", valeur("priorite-d-intervention", "REGULIERE"), "dureeMinutes", 45,
                "fenetreDebut", "09:00", "fenetreFin", "11:00", "premierJour", aujourdHui().plusDays(7).toString()));
        executer(comme(post("/api/planification/interventions"), ici, PILOTE).content(JSON.writeValueAsString(commande)));
    }

    @Alors("le milieu de vie répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("la réponse du milieu de vie contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).contains(texte);
    }

    @Alors("l'occurrence planifiée a lieu au {string}")
    public void aLieuAu(String adresse) throws Exception {
        JsonNode planifiee = JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
        assertThat(planifiee.get("occurrences").get(0).get("lieu").asString()).isEqualTo(adresse);
    }

    private void declarer(String[] acteur, String type, String adresse, String depuis) throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("type", valeur("milieu-de-vie", type));
        corps.put("adresse", adresse);
        corps.put("depuis", depuis);
        executer(comme(post(milieux(usagere)), ici, acteur).content(JSON.writeValueAsString(corps)));
    }

    private String valeur(String type, String code) throws Exception {
        String corps = mvc.perform(comme(get("/api/referentiels/" + type), ici, PILOTE)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        for (JsonNode valeur : JSON.readTree(corps)) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente des semences : " + type + "/" + code);
    }

    private LocalDate aujourdHui() {
        return LocalDate.now(ZoneId.of("America/Toronto"));
    }

    private static String milieux(UUID usager) {
        return "/api/registre-usagers/" + usager + "/milieux-de-vie";
    }

    private String lieu() {
        return "/api/planification/usagers/" + usagere + "/lieu-par-defaut";
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                      IdentifiantEtablissement etablissement, String[] acteur) {
        return requete.header("X-Telesoin-Utilisateur", acteur[0]).header("X-Telesoin-Etablissement",
                etablissement.code()).header("X-Telesoin-Roles", acteur[1]).contentType(MediaType.APPLICATION_JSON);
    }

    private static String nam() {
        String debut = "TREL%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(40, 50),
                ThreadLocalRandom.current().nextInt(51, 63), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
