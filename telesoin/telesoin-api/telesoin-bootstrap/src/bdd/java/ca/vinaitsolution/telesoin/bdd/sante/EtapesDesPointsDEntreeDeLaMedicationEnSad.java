package ca.vinaitsolution.telesoin.bdd.sante;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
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
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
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
 * Étapes de « Points d'entrée de la médication en SAD » (US-561, CE-01 à CE-11). Les requêtes portent l'identité par
 * les en-têtes du profil {@code test-postgres} : chaîne de sécurité, permissions, champ d'exercice et cloisonnement
 * sont ceux de l'application.
 */
public class EtapesDesPointsDEntreeDeLaMedicationEnSad {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String[] INTERVENANTE = {"essai.role_ts_intervenant", "ROLE_TS_INTERVENANT"};
    private static final String[] PILOTE = {"essai.role_ts_pilotage", "ROLE_TS_PILOTAGE"};
    private static final String[] ADMINISTRATION = {"essai.role_ts_administration", "ROLE_TS_ADMINISTRATION"};

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final DepotEpisodesSuivi episodes;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private UUID rita;
    private String metoprolol;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDeLaMedicationEnSad(MockMvc mvc, JdbcTemplate jdbc, DepotEpisodesSuivi episodes,
                                                     CatalogueDesModules catalogue, DepotModulesDuTenant modules,
                                                     DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.episodes = episodes;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où Rita prend du Metoprolol par voie orale")
    public void etablissementNeuf() throws Exception {
        ici = etablissements.nouveau();
        rita = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, creee_a, "
                        + "creee_par) values (?, ?, ?, 'Tremblay', 'Rita', ?, 'SAISIE_MANUELLE', ?, 'essai.bdd')",
                rita, ici.code(), nam(), Date.valueOf(LocalDate.of(1948, 5, 31)), Timestamp.from(Instant.now()));
        episodes.enregistrer(EpisodeSuivi.activer(OuvertureEpisode.priseEnCharge(new IdentifiantUsager(rita), ici,
                null), Instant.now().minus(Duration.ofDays(10)), "essai.bdd"));
        Map<String, Object> ligne = new HashMap<>();
        ligne.put("denomination", "Metoprolol 50 mg");
        ligne.put("posologie", "1 comprimé matin et soir");
        ligne.put("voie", valeur("voie-d-administration", "ORALE"));
        ligne.put("source", valeur("source-de-la-medication", "PRESCRIPTION"));
        ligne.put("prescripteur", "Dre Gagnon");
        ligne.put("debutA", Instant.now().minus(Duration.ofDays(3)).toString());
        executer(comme(post("/api/usagers/" + rita + "/sante/medication"), ici, INTERVENANTE)
                .content(JSON.writeValueAsString(ligne)));
        assertThat(reponse.getStatus()).as(texte()).isEqualTo(201);
        metoprolol = JSON.readTree(texte()).get(0).get("identifiant").asString();
    }

    @Etantdonné("une prise de Metoprolol prévue à 8 h pour Rita")
    public void prevue() throws Exception {
        prevoir();
        statut(201);
    }

    @Etantdonné("la voie orale réservée par l'administration au champ {string}")
    public void voieReservee(String champ) throws Exception {
        Map<String, Object> regle = Map.of("champs", List.of(valeur("profession", champ)),
                "motifDeCorrectionExige", false);
        executer(comme(put("/api/consignation/regles/ADMINISTRATION_DE_MEDICAMENT/"
                + valeur("voie-d-administration", "ORALE")), ici, ADMINISTRATION).content(JSON.writeValueAsString(regle)));
        assertThat(reponse.getStatus()).as(texte()).isBetween(200, 299);
    }

    @Quand("l'intervenante lit la médication en SAD de Rita")
    public void lire() throws Exception {
        executer(comme(get(adresse()), ici, INTERVENANTE));
    }

    @Quand("l'intervenante d'un autre établissement lit la médication en SAD de Rita")
    public void lireAilleurs() throws Exception {
        intervenanteAdministre();
        statut(201);
        executer(comme(get(adresse()), etablissements.nouveau(), INTERVENANTE));
    }

    @Quand("l'intervenante prévoit une prise de Metoprolol à 8 h")
    public void prevoir() throws Exception {
        administrer(INTERVENANTE, administration("PREVUE", Map.of("prevueA", huitHeures(), "dose", "1 comprimé")));
    }

    @Quand("l'intervenante consigne la prise de 8 h donnée")
    public void documenter() throws Exception {
        String prevue = JSON.readTree(texte()).get("administrations").get(0).get("identifiant").asString();
        administrer(INTERVENANTE, administration("DONNEE", Map.of("administreeA", huitHeures(), "dose", "1 comprimé",
                "realise", prevue)));
    }

    @Quand("l'intervenante consigne une prise non donnée sans motif")
    public void nonDonneeSansMotif() throws Exception {
        administrer(INTERVENANTE, administration("NON_DONNEE", Map.of()));
    }

    @Quand("le pilotage consigne une prise de Metoprolol donnée")
    public void pilotageAdministre() throws Exception {
        administrer(PILOTE, donnee(Map.of()));
    }

    @Quand("l'intervenante consigne une prise de Metoprolol donnée")
    public void intervenanteAdministre() throws Exception {
        administrer(INTERVENANTE, donnee(Map.of()));
    }

    @Quand("l'intervenante consigne une prise donnée en y joignant une validation, une préparation et une distribution")
    public void horsDuCircuit() throws Exception {
        administrer(INTERVENANTE, donnee(Map.of("validationPharmaceutique", true, "preparation", "Pilulier préparé",
                "distribution", "Pharmacie communautaire")));
    }

    @Quand("l'intervenante demande une validation pharmaceutique")
    public void validation() throws Exception {
        executer(comme(post(adresse() + "/validations"), ici, INTERVENANTE).content("{}"));
    }

    @Quand("l'intervenante consigne une réaction {string} au Metoprolol, versée au volet, avec une suite")
    public void reaction(String reaction) throws Exception {
        Map<String, Object> corps = observation("PRISE_CONFORME");
        corps.put("reaction", reaction);
        corps.put("intervention", "Antihistaminique, médecin avisé");
        corps.put("allergie", Map.of("substance", "Metoprolol", "categorie",
                valeur("categorie-d-allergie", "MEDICAMENT"), "criticite", valeur("criticite-d-allergie", "MODEREE")));
        corps.put("suite", Map.of("libelle", "Réévaluer la peau demain", "echeance",
                Instant.now().plus(Duration.ofDays(1)).truncatedTo(ChronoUnit.SECONDS).toString()));
        observer(corps);
    }

    @Quand("l'intervenante consigne l'adhésion {string} sans intervention")
    public void ecart(String adhesion) throws Exception {
        observer(observation(adhesion));
    }

    @Alors("la médication en SAD répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(texte()).isEqualTo(attendu);
    }

    @Alors("la médication en SAD est refusée")
    public void refusee() throws Exception {
        assertThat(reponse.getStatus()).as(texte()).isBetween(400, 499);
    }

    @Alors("la réponse de la médication en SAD contient {string}")
    public void contient(String attendu) throws Exception {
        assertThat(texte()).contains(attendu);
    }

    @Alors("la réponse de la médication en SAD ne contient pas {string}")
    public void neContientPas(String absent) throws Exception {
        assertThat(texte().toLowerCase()).doesNotContain(absent.toLowerCase());
    }

    @Alors("la réponse de la médication en SAD ne porte aucune administration ni aucun suivi")
    public void rienDeRita() throws Exception {
        JsonNode corps = JSON.readTree(texte());
        assertThat(corps.get("medicaments")).isEmpty();
        assertThat(corps.get("administrations")).isEmpty();
        assertThat(corps.get("observations")).isEmpty();
    }

    @Alors("le volet allergique de Rita porte {string}")
    public void allergie(String substance) {
        assertThat(jdbc.queryForList("select substance from sante_allergie where etablissement = ? and usager_id = ?",
                String.class, ici.code(), rita)).containsExactly(substance);
    }

    @Alors("une tâche d'origine {string} est ouverte pour Rita")
    public void tache(String origine) throws Exception {
        String observation = JSON.readTree(texte()).get("observations").get(0).get("identifiant").asString();
        assertThat(jdbc.queryForList("select fait_declencheur from tache where etablissement = ? and usager_id = ? "
                + "and origine = ?", UUID.class, ici.code(), rita, origine)).containsExactly(UUID.fromString(observation));
    }

    @Alors("le journal porte {string} pour Rita")
    public void journal(String acte) {
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ? "
                + "and usager_id = ? and reussi", Long.class, ici.code(), acte, rita)).isEqualTo(1);
    }

    private Map<String, Object> administration(String issue, Map<String, Object> champs) {
        Map<String, Object> corps = new HashMap<>(champs);
        corps.put("medicament", metoprolol);
        corps.put("issue", issue);
        return corps;
    }

    private Map<String, Object> donnee(Map<String, Object> champs) {
        Map<String, Object> corps = administration("DONNEE", champs);
        corps.put("administreeA", huitHeures());
        corps.put("dose", "1 comprimé");
        return corps;
    }

    private Map<String, Object> observation(String adhesion) throws Exception {
        Map<String, Object> corps = new HashMap<>();
        corps.put("medicament", metoprolol);
        corps.put("observeeA", huitHeures());
        corps.put("adhesion", valeur("adhesion-a-la-medication", adhesion));
        return corps;
    }

    private void administrer(String[] acteur, Map<String, Object> corps) throws Exception {
        executer(comme(post(adresse() + "/administrations"), ici, acteur).content(JSON.writeValueAsString(corps)));
    }

    private void observer(Map<String, Object> corps) throws Exception {
        executer(comme(post(adresse() + "/observations"), ici, INTERVENANTE).content(JSON.writeValueAsString(corps)));
    }

    private static String huitHeures() {
        return Instant.now().minus(Duration.ofHours(2)).truncatedTo(ChronoUnit.SECONDS).toString();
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

    private String adresse() {
        return "/api/usagers/" + rita + "/sante/suivi-de-la-medication";
    }

    private String texte() throws Exception {
        return reponse.getContentAsString(StandardCharsets.UTF_8);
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
        String debut = "TREM%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(30, 40),
                ThreadLocalRandom.current().nextInt(51, 63), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
