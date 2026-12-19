package ca.vinaitsolution.telesoin.bdd.conservation;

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
import java.sql.Timestamp;
import java.time.LocalDate;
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
 * Étapes de « Points d'entrée de la conservation » (lot TI 9, CE-01 à CE-19), dans l'application
 * démarrée sur PostgreSQL : l'identité passe par les en-têtes du profil {@code test-postgres}.
 */
public class EtapesDesPointsDEntreeDeLaConservation {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String ADMINISTRATION = "ROLE_TS_ADMINISTRATION";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private UUID usager;
    private String gel;
    private String epuration;
    private MockHttpServletResponse reponse;

    public EtapesDesPointsDEntreeDeLaConservation(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                                  DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf pour la conservation")
    public void etablissementNeuf() {
        ici = etablissements.nouveau();
    }

    @Etantdonné("un usager de l'établissement inscrit le {string}")
    public void usagerInscrit(String jour) {
        usager = UUID.randomUUID();
        jdbc.update("insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance, source, "
                        + "creee_a, creee_par) values (?, ?, ?, 'Nom', 'Prénom', ?, 'SAISIE_MANUELLE', ?, 'essai.bdd')",
                usager, ici.code(), nam(), java.sql.Date.valueOf(LocalDate.of(1940, 1, 1)),
                Timestamp.valueOf(LocalDate.parse(jour).atTime(12, 0)));
    }

    @Etantdonné("la règle {string} fixée à {int} mois après l'inscription")
    public void regleFixee(String categorie, int mois) throws Exception {
        fixer("admin.a", categorie, mois, "INSCRIPTION", "Calendrier approuvé, règle 100-12");
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(201);
    }

    @Etantdonné("{string} a gelé cet usager")
    public void aGele(String qui) throws Exception {
        geler(qui, "Recours", "Contentieux 2026-44");
        assertThat(reponse.getStatus()).isEqualTo(201);
        gel = corps().get("identifiant").asString();
    }

    @Etantdonné("{string} a proposé une épuration")
    public void aPropose(String qui) throws Exception {
        proposer(qui);
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(201);
    }

    @Quand("{string} lit le calendrier de conservation")
    public void litLeCalendrier(String qui) throws Exception {
        executer(admin(get("/api/conservation/calendrier"), ici, qui));
    }

    @Quand("une intervenante lit le calendrier de conservation")
    public void intervenanteLitLeCalendrier() throws Exception {
        executer(intervenante(get("/api/conservation/calendrier")));
    }

    @Quand("{string} fixe la règle {string} à {int} mois après {string} avec la référence {string}")
    public void fixer(String qui, String categorie, int mois, String depart, String reference) throws Exception {
        Map<String, Object> corps = new HashMap<>(Map.of("categorie", categorie(categorie), "dureeMois", mois,
                "permanente", false, "pointDeDepart", depart, "enVigueurLe", "2020-01-01"));
        corps.put("referenceDApprobation", reference);
        executer(admin(post("/api/conservation/calendrier"), ici, qui).content(JSON.writeValueAsString(corps)));
    }

    @Quand("une intervenante fixe la règle {string} à {int} mois")
    public void intervenanteFixe(String categorie, int mois) throws Exception {
        executer(intervenante(post("/api/conservation/calendrier")).content(JSON.writeValueAsString(Map.of(
                "categorie", categorie(categorie), "dureeMois", mois, "permanente", false,
                "pointDeDepart", "INSCRIPTION", "enVigueurLe", "2020-01-01", "referenceDApprobation", "Règle 100"))));
    }

    @Quand("{string} gèle l'usager pour le motif {string} sur l'autorité {string}")
    public void geler(String qui, String motif, String autorite) throws Exception {
        executer(admin(post("/api/conservation/gels"), ici, qui).content(JSON.writeValueAsString(Map.of(
                "usager", usager.toString(), "motif", motif, "autorite", autorite))));
    }

    @Quand("{string} gèle un usager inconnu")
    public void gelerInconnu(String qui) throws Exception {
        usager = UUID.randomUUID();
        geler(qui, "Recours", "Contentieux");
    }

    @Quand("{string} lève le gel")
    public void lever(String qui) throws Exception {
        executer(admin(post("/api/conservation/gels/" + gel + "/levee"), ici, qui).content(JSON.writeValueAsString(
                Map.of("motif", "Recours réglé", "autorite", "Contentieux"))));
    }

    @Quand("une administratrice d'un autre établissement lève le gel")
    public void leverAilleurs() throws Exception {
        executer(admin(post("/api/conservation/gels/" + gel + "/levee"), etablissements.nouveau(), "admin.a")
                .content(JSON.writeValueAsString(Map.of("motif", "m", "autorite", "a"))));
    }

    @Quand("{string} propose une épuration")
    public void proposer(String qui) throws Exception {
        executer(admin(post("/api/conservation/epurations"), ici, qui));
        if (reponse.getStatus() == 201) {
            epuration = corps().get("identifiant").asString();
        }
    }

    @Quand("{string} approuve l'épuration")
    public void approuver(String qui) throws Exception {
        executer(admin(post("/api/conservation/epurations/" + epuration + "/approbation"), ici, qui).content("{}"));
    }

    @Quand("{string} refuse l'épuration pour le motif {string}")
    public void refuser(String qui, String motif) throws Exception {
        executer(admin(post("/api/conservation/epurations/" + epuration + "/refus"), ici, qui)
                .content(JSON.writeValueAsString(Map.of("motif", motif))));
    }

    @Quand("une administratrice d'un autre établissement lit l'épuration")
    public void lireAilleurs() throws Exception {
        executer(admin(get("/api/conservation/epurations/" + epuration), etablissements.nouveau(), "admin.a"));
    }

    @Quand("une intervenante lit les épurations")
    public void intervenanteLitLesEpurations() throws Exception {
        executer(intervenante(get("/api/conservation/epurations")));
    }

    @Alors("le point d'entrée répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("le calendrier compte la catégorie {string} à fixer")
    public void categorieAFixer(String libelle) throws Exception {
        JsonNode enVigueur = categorieLue(libelle).get("enVigueur");
        assertThat(enVigueur == null || enVigueur.isNull()).as("aucune règle en vigueur").isTrue();
    }

    @Alors("la règle en vigueur de {string} est la version {int}")
    public void enVigueur(String libelle, int version) throws Exception {
        assertThat(categorieLue(libelle).get("enVigueur").get("version").asInt()).isEqualTo(version);
    }

    @Alors("la liste des gels montre un gel actif")
    public void gelActif() throws Exception {
        assertThat(lire(admin(get("/api/conservation/gels"), ici, "admin.a")).findValuesAsString("actif"))
                .containsExactly("true");
    }

    @Alors("la liste des gels ne montre aucun gel actif")
    public void aucunGelActif() throws Exception {
        assertThat(lire(admin(get("/api/conservation/gels"), ici, "admin.a")).findValuesAsString("actif"))
                .containsOnly("false");
    }

    @Alors("la proposition compte {int} élément")
    public void elements(int nombre) throws Exception {
        assertThat(corps().get("elements")).hasSize(nombre);
    }

    @Alors("le rapport d'exécution compte {int} détruit")
    public void detruits(int nombre) throws Exception {
        assertThat(corps().get("rapport").get("detruits").asInt()).isEqualTo(nombre);
    }

    @Alors("l'usager est toujours en base")
    public void enBase() {
        assertThat(jdbc.queryForObject("select count(*) from usager where identifiant = ?", Long.class, usager)).isOne();
    }

    @Alors("l'usager n'est plus en base")
    public void plusEnBase() {
        assertThat(jdbc.queryForObject("select count(*) from usager where identifiant = ?", Long.class, usager)).isZero();
    }

    @Alors("son instruction de destruction a un journal d'effacement")
    public void journalDEffacement() throws Exception {
        String instruction = corps().get("rapport").get("resultats").get(0).get("instruction").asString();
        assertThat(jdbc.queryForObject("select count(*) from journal_effacement where instruction = ?::uuid",
                Long.class, instruction)).isOne();
    }

    @Alors("l'épuration est « Refusée »")
    public void refusee() throws Exception {
        assertThat(corps().get("situationEnClair").asString()).isEqualTo("Refusée");
    }

    private JsonNode categorieLue(String libelle) throws Exception {
        for (JsonNode categorie : lire(admin(get("/api/conservation/calendrier"), ici, "admin.a")).get("categories")) {
            if (categorie.get("libelle").asString().equals(libelle)) {
                return categorie;
            }
        }
        throw new AssertionError("catégorie absente : " + libelle);
    }

    private String categorie(String libelle) throws Exception {
        return categorieLue(libelle).get("identifiant").asString();
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode corps() throws Exception {
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        MockHttpServletResponse lue = mvc.perform(requete).andReturn().getResponse();
        assertThat(lue.getStatus()).as("lecture préparatoire").isBetween(200, 299);
        return JSON.readTree(lue.getContentAsString(StandardCharsets.UTF_8));
    }

    private MockHttpServletRequestBuilder intervenante(MockHttpServletRequestBuilder requete) {
        return requete.header("X-Telesoin-Utilisateur", "essai.role_ts_intervenant")
                .header("X-Telesoin-Etablissement", ici.code()).header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT")
                .contentType(MediaType.APPLICATION_JSON);
    }

    private static MockHttpServletRequestBuilder admin(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String qui) {
        return requete.header("X-Telesoin-Utilisateur", qui).header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", ADMINISTRATION).contentType(MediaType.APPLICATION_JSON);
    }

    /** Un NAM valide et propre au scénario : la base refuse deux usagers au même NAM. */
    private static String nam() {
        String debut = "CONB%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
