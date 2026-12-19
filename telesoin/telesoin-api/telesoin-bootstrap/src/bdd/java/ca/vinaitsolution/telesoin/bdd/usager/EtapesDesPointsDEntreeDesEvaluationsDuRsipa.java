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
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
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
 * Étapes de « Points d'entrée de l'import des évaluations du RSIPA » (US-557, CE-01 à CE-08). Les requêtes portent
 * l'identité par les en-têtes du profil {@code test-postgres} : chaîne de sécurité, permissions et cloisonnement sont
 * ceux de l'application. Les usagers et le fichier sont fictifs.
 */
public class EtapesDesPointsDEntreeDesEvaluationsDuRsipa {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String[] INSCRIPTION = {"essai.role_ts_inscription", "ROLE_TS_INSCRIPTION"};
    private static final String[] INTERVENANTE = {"essai.role_ts_intervenant", "ROLE_TS_INTERVENANT"};
    private static final String[] PILOTE = {"essai.role_ts_pilotage", "ROLE_TS_PILOTAGE"};
    private static final String ENTETE = "NAM;NO_USAGER_RSIPA;NOM;DATE_EVALUATION;PROFIL_ISO_SMAF;SCORE_SMAF;"
            + "TYPE_EVALUATION;NO_EVALUATION;SOMMAIRE_OEMC";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private final Map<String, UUID> usagers = new HashMap<>();
    private final Map<String, String> nams = new HashMap<>();
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDesEvaluationsDuRsipa(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                                        DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où Louise et Marc portent leur identifiant RSIPA")
    public void etablissementNeuf() throws Exception {
        ici = etablissements.nouveau();
        inscrire("Louise", "Tremblay", "R-1001");
        inscrire("Marc", "Gagnon", "R-1002");
    }

    @Etantdonné("le fichier RSIPA de la ligne sûre de Louise déjà versé")
    public void dejaVerse() throws Exception {
        envoyer("/versements", INSCRIPTION, corps(null, ligneSure()));
        statut(201);
    }

    @Quand("l'inscription essaie le fichier RSIPA de la ligne sûre de Louise")
    public void essayer() throws Exception {
        envoyer("/essais", INSCRIPTION, corps(null, ligneSure()));
    }

    @Quand("l'intervenante essaie le fichier RSIPA de la ligne sûre de Louise")
    public void intervenanteEssaie() throws Exception {
        envoyer("/essais", INTERVENANTE, corps(null, ligneSure()));
    }

    @Quand("l'inscription verse le fichier RSIPA de la ligne sûre de Louise")
    public void verser() throws Exception {
        envoyer("/versements", INSCRIPTION, corps(null, ligneSure()));
    }

    @Quand("l'inscription verse la ligne RSIPA ambiguë tranchée pour Marc")
    public void verserAmbigue() throws Exception {
        envoyer("/versements", INSCRIPTION, corps(List.of(Map.of("ligne", 2, "usager", usagers.get("Marc").toString())),
                nams.get("Louise") + ";R-1002;;" + aujourdHui().minusDays(30) + ";9;;;;"));
    }

    @Quand("l'inscription essaie un fichier RSIPA vide")
    public void fichierVide() throws Exception {
        envoyer("/essais", INSCRIPTION, "{\"nom\":\"vide.csv\",\"contenu\":\"\"}");
    }

    @Quand("l'inscription décrit un format RSIPA séparé par des virgules")
    public void decrireUnFormat() throws Exception {
        Map<String, Object> format = new HashMap<>();
        format.put("encodage", "UTF_8");
        format.put("separateur", "VIRGULE");
        format.put("dates", "AAAA_MM_JJ");
        format.put("systemeSource", "RSIPA");
        format.put("colonnes", Map.of("NAM", "NAM", "DATE_EVALUATION", "DATE", "PROFIL_ISO_SMAF", "PROFIL"));
        format.put("motif", "Export réel reçu de l'organisme");
        envoyer("/format", INSCRIPTION, JSON.writeValueAsString(format));
    }

    @Quand("l'intervenante lit les évaluations RSIPA de {word}")
    public void lire(String prenom) throws Exception {
        reponse = mvc.perform(comme(get(evaluations(usagers.get(prenom))), ici, INTERVENANTE)).andReturn()
                .getResponse();
    }

    @Quand("le pilotage d'un autre établissement lit les évaluations RSIPA de Louise")
    public void lireAilleurs() throws Exception {
        reponse = mvc.perform(comme(get(evaluations(usagers.get("Louise"))), etablissements.nouveau(), PILOTE))
                .andReturn().getResponse();
    }

    @Alors("l'import RSIPA répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("la réponse de l'import RSIPA contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(reponse.getContentAsString(StandardCharsets.UTF_8)).contains(texte);
    }

    @Alors("aucune évaluation RSIPA n'est versée")
    public void rienDeVerse() {
        assertThat(jdbc.queryForObject("select count(*) from evaluation_rsipa where etablissement = ?", Long.class,
                ici.code())).isZero();
    }

    private void inscrire(String prenom, String nom, String rsipa) throws Exception {
        UUID usager = UUID.randomUUID();
        String nam = nam(nom);
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, creee_a, "
                + "creee_par) values (?, ?, ?, ?, ?, ?, 'SAISIE_MANUELLE', ?, 'essai.bdd')", usager, ici.code(), nam,
                nom, prenom, Date.valueOf(LocalDate.of(1948, 3, 12)), Timestamp.from(Instant.now()));
        jdbc.update("insert into fiche_usager (usager_id, etablissement, version) values (?, ?, 1)", usager,
                ici.code());
        UUID systeme = systemeRsipa();
        jdbc.update("insert into fiche_usager_identifiant_source (usager_id, etablissement, rang, systeme_valeur_id, "
                + "valeur) values (?, ?, 1, ?, ?)", usager, ici.code(), systeme, rsipa);
        usagers.put(prenom, usager);
        nams.put(prenom, nam);
    }

    /** Le système source RSIPA, semé à la première lecture de la liste (ADR-0169). */
    private UUID systemeRsipa() throws Exception {
        String corps = mvc.perform(comme(get("/api/referentiels/systeme-source"), ici, PILOTE)).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8);
        for (tools.jackson.databind.JsonNode valeur : JSON.readTree(corps)) {
            if (valeur.get("code").asString().equals("RSIPA")) {
                return UUID.fromString(valeur.get("id").asString());
            }
        }
        throw new AssertionError("le système source RSIPA est absent des semences");
    }

    private String ligneSure() {
        return nams.get("Louise") + ";R-1001;Tremblay;" + aujourdHui().minusDays(10) + ";7;-38,5;Réévaluation;E-77;"
                + "Aide au bain";
    }

    private static String corps(List<Map<String, Object>> decisions, String ligne) throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("nom", "export-rsipa.csv");
        corps.put("contenu", Base64.getEncoder().encodeToString((ENTETE + "\r\n" + ligne)
                .getBytes(StandardCharsets.UTF_8)));
        corps.put("decisions", decisions);
        return JSON.writeValueAsString(corps);
    }

    private void envoyer(String chemin, String[] acteur, String corps) throws Exception {
        reponse = mvc.perform(comme(post("/api/registre-usagers/rsipa" + chemin), ici, acteur).content(corps))
                .andReturn().getResponse();
    }

    private static String evaluations(UUID usager) {
        return "/api/registre-usagers/" + usager + "/evaluations-rsipa";
    }

    private static LocalDate aujourdHui() {
        return LocalDate.now(ZoneId.of("America/Toronto"));
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                      IdentifiantEtablissement etablissement, String[] acteur) {
        return requete.header("X-Telesoin-Utilisateur", acteur[0]).header("X-Telesoin-Etablissement",
                etablissement.code()).header("X-Telesoin-Roles", acteur[1]).contentType(MediaType.APPLICATION_JSON);
    }

    private static String nam(String nom) {
        String debut = (nom.substring(0, 3) + "R").toUpperCase() + "%02d%02d%02d".formatted(
                ThreadLocalRandom.current().nextInt(30, 40), ThreadLocalRandom.current().nextInt(51, 63),
                ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
