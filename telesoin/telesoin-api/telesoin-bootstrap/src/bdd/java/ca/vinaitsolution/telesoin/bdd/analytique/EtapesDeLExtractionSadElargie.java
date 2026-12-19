package ca.vinaitsolution.telesoin.bdd.analytique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationAnalytique;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.persistance.DossierSadDEssai;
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
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Extraction pseudonymisée SAD élargie » (US-619, CE-01 à CE-07), dans l'application démarrée sur
 * PostgreSQL : les six vues SAD (Liquibase 266, ADR-0222) lues par les points d'entrée existants du constructeur de
 * rapports et du flux OData, sans changement de code.
 */
public class EtapesDeLExtractionSadElargie {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private DossierSadDEssai.Dossier dossier;
    private MockHttpServletResponse reponse;
    private String compte;
    private String motDePasse;

    public EtapesDeLExtractionSadElargie(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                        DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement au dossier SAD complet, constructeur de rapports activé")
    public void dossierComplet() {
        ici = etablissements.nouveau();
        dossier = DossierSadDEssai.peupler(jdbc, ici, UUID.randomUUID());
        activer(ici, ActivationAnalytique.CONSTRUCTEUR);
    }

    @Etantdonné("un compte de lecture SAD ouvert avec le flux OData activé")
    public void compteDeLecture() throws Exception {
        activer(ici, ActivationAnalytique.ACCES_EN_LECTURE);
        activer(ici, ActivationAnalytique.FLUX_ODATA);
        executer(comme(post("/api/exploitation/etablissements/" + ici.code() + "/lecture-analytique"),
                IdentifiantEtablissement.capitaleNationale(), "exploitation.bdd", "ROLE_TS_SUPER_ADMIN")
                .content("{\"usage\":\"sad" + UUID.randomUUID().toString().substring(0, 6) + "\"}"));
        repond(201);
        compte = corps().get("compte").get("nom").asString();
        motDePasse = corps().get("motDePasse").asString();
    }

    @Quand("le pilote lit le catalogue des vues SAD")
    public void catalogue() throws Exception {
        executer(pilote(get("/api/rapports/analytique/catalogue"), ici));
    }

    @Quand("le pilote compte {string} par {string}")
    public void compter(String vue, String colonne) throws Exception {
        executer(pilote(post("/api/rapports/analytique/apercu"), ici).content(definition(vue, List.of(colonne), true)));
    }

    @Quand("le pilote exporte en CSV toutes les colonnes de {string}")
    public void exporter(String vue) throws Exception {
        List<String> colonnes = jdbc.queryForList("select column_name from information_schema.columns "
                + "where table_schema = 'analytique' and table_name = ? order by ordinal_position", String.class, vue);
        executer(pilote(post("/api/rapports/analytique/csv"), ici).content(definition(vue, colonnes, false)));
    }

    @Quand("le pilote d'un autre établissement compte {string} par {string}")
    public void autreEtablissement(String vue, String colonne) throws Exception {
        IdentifiantEtablissement ailleurs = etablissements.nouveau();
        activer(ailleurs, ActivationAnalytique.CONSTRUCTEUR);
        executer(pilote(post("/api/rapports/analytique/apercu"), ailleurs)
                .content(definition(vue, List.of(colonne), true)));
    }

    @Quand("une intervenante compte {string} par {string}")
    public void intervenante(String vue, String colonne) throws Exception {
        executer(comme(post("/api/rapports/analytique/apercu"), ici, "essai.role_ts_intervenant",
                "ROLE_TS_INTERVENANT").content(definition(vue, List.of(colonne), true)));
    }

    @Quand("l'outil de BI lit l'ensemble SAD {string}")
    public void outilDeBi(String ensemble) throws Exception {
        executer(get("/api/analytique/odata/" + ensemble).header(HttpHeaders.AUTHORIZATION, "Basic "
                + Base64.getEncoder().encodeToString((compte + ":" + motDePasse).getBytes(StandardCharsets.UTF_8))));
    }

    @Alors("l'extraction SAD répond {int}")
    public void repond(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(texte()).isEqualTo(attendu);
    }

    @Alors("le catalogue contient les vues SAD {string}")
    public void catalogueContient(String vues) throws Exception {
        assertThat(corps().findValuesAsString("nom")).containsAll(Arrays.asList(vues.split(",\\s*")));
    }

    @Alors("le compte SAD donne {int} pour {string}")
    public void compteDonne(int nombre, String valeur) throws Exception {
        JsonNode lignes = corps().get("lignes");
        assertThat(lignes).as(texte()).hasSize(1);
        assertThat(lignes.get(0).get(0).asString()).isEqualTo(valeur);
        assertThat(lignes.get(0).get(1).asInt()).isEqualTo(nombre);
    }

    @Alors("le compte SAD est vide")
    public void compteVide() throws Exception {
        assertThat(corps().get("lignes")).isEmpty();
    }

    @Alors("l'extraction SAD ne contient ni identifiant brut, ni nom, ni NAM, ni texte libre")
    public void sansIdentite() throws Exception {
        String extraite = texte();
        assertThat(extraite).isNotBlank();
        dossier.identifiantsBruts().forEach(brut -> assertThat(extraite).doesNotContain(brut.toString()));
        DossierSadDEssai.MARQUES_IDENTIFIANTES.forEach(marque -> assertThat(extraite).doesNotContainIgnoringCase(marque));
    }

    @Alors("l'extraction SAD porte le pseudonyme de l'usager")
    public void pseudonyme() throws Exception {
        String attendu = jdbc.queryForObject("select analytique.pseudonyme(?, ?)", String.class, dossier.usager(),
                ici.code());
        assertThat(attendu).hasSize(64);
        assertThat(texte()).contains(attendu);
    }

    private void activer(IdentifiantEtablissement etablissement, String parametre) {
        jdbc.update("insert into parametre_etablissement (etablissement, module_cle, cle, saisie_a, valeur, effectif_du, "
                        + "auteur) values (?, ?, ?, ?, 'true', ?, 'essai')", etablissement.code(),
                ActivationAnalytique.MODULE, parametre, Timestamp.from(Instant.now()),
                Date.valueOf(LocalDate.of(2020, 1, 1)));
    }

    private static String definition(String vue, List<String> colonnes, boolean compter) throws Exception {
        return JSON.writeValueAsString(Map.of("vue", vue, "colonnes", colonnes, "filtres", List.of(),
                "compter", compter));
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private String texte() throws Exception {
        return reponse.getContentAsString(StandardCharsets.UTF_8);
    }

    private JsonNode corps() throws Exception {
        return JSON.readTree(texte());
    }

    private static MockHttpServletRequestBuilder pilote(MockHttpServletRequestBuilder requete,
                                                        IdentifiantEtablissement etablissement) {
        return comme(requete, etablissement, "pilote.bdd", "ROLE_TS_PILOTAGE");
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String utilisateur,
                                                       String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }
}
