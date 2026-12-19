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
 * Étapes de « Points d'entrée des heures autorisées CES/AAD au dossier » (US-559, CE-01 à CE-09). Les requêtes portent
 * l'identité par les en-têtes du profil {@code test-postgres} : chaîne de sécurité, permissions et cloisonnement sont
 * ceux de l'application.
 */
public class EtapesDesPointsDEntreeDesHeuresAutorisees {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String[] INTERVENANTE = {"essai.role_ts_intervenant", "ROLE_TS_INTERVENANT"};
    private static final String[] PILOTE = {"essai.role_ts_pilotage", "ROLE_TS_PILOTAGE"};
    private static final String SERVICE = "SOINS_INFIRMIERS";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private UUID usagere;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDesHeuresAutorisees(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                                     DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où l'usagère en allocation directe est inscrite")
    public void etablissementNeuf() {
        ici = etablissements.nouveau();
        usagere = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, creee_a, "
                        + "creee_par) values (?, ?, ?, 'Tremblay', 'Louise', ?, 'SAISIE_MANUELLE', ?, 'essai.bdd')",
                usagere, ici.code(), nam(), Date.valueOf(LocalDate.of(1948, 3, 12)), Timestamp.from(Instant.now()));
    }

    @Etantdonné("{string} heures par semaine autorisées à l'usagère")
    public void autorisees(String heures) throws Exception {
        autoriser(INTERVENANTE, corps(heures, aujourdHui().minusMonths(1).toString(), null));
        statut(201);
    }

    @Quand("l'intervenante autorise {string} heures par semaine de {string}")
    public void intervenanteAutorise(String heures, String service) throws Exception {
        Map<String, Object> corps = corps(heures, aujourdHui().minusMonths(1).toString(), null);
        corps.put("service", valeur("service-offert", service));
        autoriser(INTERVENANTE, corps);
    }

    @Quand("l'intervenante autorise {string} heures par semaine en remplacement des précédentes")
    public void remplacer(String heures) throws Exception {
        String precedente = JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8)).get("enVigueur").get(0)
                .get("identifiant").asString();
        autoriser(INTERVENANTE, corps(heures, aujourdHui().toString(), precedente));
    }

    @Quand("l'intervenante autorise {string} heures par semaine depuis {string}")
    public void intervenanteAutoriseDepuis(String heures, String du) throws Exception {
        autoriser(INTERVENANTE, corps(heures, du, null));
    }

    @Quand("le pilotage autorise {string} heures par semaine")
    public void piloteAutorise(String heures) throws Exception {
        autoriser(PILOTE, corps(heures, aujourdHui().toString(), null));
    }

    @Quand("l'intervenante autorise {string} heures par semaine en y joignant {string} heures effectuées")
    public void avecHeuresEffectuees(String heures, String effectuees) throws Exception {
        Map<String, Object> corps = corps(heures, aujourdHui().toString(), null);
        corps.put("heuresEffectuees", effectuees);
        autoriser(INTERVENANTE, corps);
    }

    @Quand("le pilotage lit les heures autorisées")
    public void lire() throws Exception {
        executer(comme(get(adresse(usagere)), ici, PILOTE));
    }

    @Quand("le pilotage lit les heures autorisées d'un usager inconnu")
    public void lireInconnu() throws Exception {
        executer(comme(get(adresse(UUID.randomUUID())), ici, PILOTE));
    }

    @Quand("le pilotage d'un autre établissement lit les heures autorisées de l'usagère")
    public void lireAilleurs() throws Exception {
        executer(comme(get(adresse(usagere)), etablissements.nouveau(), PILOTE));
    }

    @Alors("les heures autorisées répondent {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("la réponse des heures autorisées contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).contains(texte);
    }

    @Alors("la réponse des heures autorisées ne porte aucune heure effectuée")
    public void aucuneHeureEffectuee() throws Exception {
        JsonNode corps = JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
        assertThat(corps.toString()).doesNotContain("ffectu");
        assertThat(corps.get("enVigueur").get(0).get("heures").decimalValue()).isEqualByComparingTo("12");
    }

    private Map<String, Object> corps(String heures, String du, String remplace) throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("heures", heures);
        corps.put("periodicite", "SEMAINE");
        corps.put("service", valeur("service-offert", SERVICE));
        corps.put("du", du);
        corps.put("decideeLe", aujourdHui().minusMonths(1).toString());
        corps.put("reference", "D-2026-118");
        corps.put("remplace", remplace);
        return corps;
    }

    private void autoriser(String[] acteur, Map<String, Object> corps) throws Exception {
        executer(comme(post(adresse(usagere)), ici, acteur).content(JSON.writeValueAsString(corps)));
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

    private static String adresse(UUID usager) {
        return "/api/registre-usagers/" + usager + "/heures-autorisees";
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
        String debut = "TREL%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(30, 40),
                ThreadLocalRandom.current().nextInt(51, 63), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
