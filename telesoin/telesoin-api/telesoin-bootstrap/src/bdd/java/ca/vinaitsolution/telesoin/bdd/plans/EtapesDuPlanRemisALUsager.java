package ca.vinaitsolution.telesoin.bdd.plans;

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
import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Le plan remis à l'usager » (US-563, CE-01 à CE-07, ADR-0179).
 *
 * <p>Les requêtes portent l'identité par les en-têtes du profil {@code test-postgres} : la chaîne de sécurité, les
 * permissions, la sécurité au niveau des lignes et le cloisonnement sont ceux de l'application.
 */
public class EtapesDuPlanRemisALUsager {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String INTERVENANTE = "essai.role_ts_intervenant";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private String louise;
    private String plan;
    private MockHttpServletResponse reponse;

    public EtapesDuPlanRemisALUsager(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                     DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où le PTI de Louise a deux versions")
    public void ptiEnDeuxVersions() throws Exception {
        ici = etablissements.nouveau();
        louise = lire(comme(post("/api/registre-usagers"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Louise",
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148")))).get("identifiant").asString();
        Map<String, Object> element = new HashMap<>(Map.of("problematique", "Plaie au talon", "objectif",
                "Cicatrisation", "moyens", "Pansement aux deux jours", "etat", "ACTIF"));
        plan = lire(intervenante(post(plans()), ici).content(JSON.writeValueAsString(Map.of("type",
                typeDePlan("PTI"), "titre", "PTI de Louise", "contenu", Map.of("enVigueurLe",
                        LocalDate.now().minusDays(10).toString(), "elements", List.of(element))))))
                .get("identifiant").asString();
        element.put("cle", lire(intervenante(get(plans() + "/" + plan), ici)).get("courante").get("elements").get(0)
                .get("cle").asString());
        element.put("objectif", "Cicatrisation complète");
        lire(intervenante(post(plans() + "/" + plan + "/versions"), ici).content(JSON.writeValueAsString(Map.of(
                "versionLue", 1, "contenu", Map.of("enVigueurLe", LocalDate.now().minusDays(1).toString(), "motif",
                        "Bilan de la semaine", "elements", List.of(element))))));
    }

    @Quand("l'intervenante remet le plan de Louise")
    public void remettreParDefaut() throws Exception {
        executer(intervenante(get(remise("")), ici));
    }

    @Quand("l'intervenante remet le plan de Louise en {string}")
    public void remettreEn(String langue) throws Exception {
        executer(intervenante(get(remise("?langue=" + langue)), ici));
    }

    @Quand("l'intervenante remet la version {int} du plan de Louise")
    public void remettreLaVersion(int version) throws Exception {
        executer(intervenante(get(remise("?version=" + version)), ici));
    }

    @Quand("le pilotage remet la version {int} du plan de Louise en {string}")
    public void pilotageRemet(int version, String langue) throws Exception {
        executer(comme(get(remise("?version=" + version + "&langue=" + langue)), ici, "essai.pilotage",
                "ROLE_TS_PILOTAGE"));
    }

    @Quand("un compte d'usager remet le plan de Louise")
    public void usagerRemet() throws Exception {
        executer(comme(get(remise("")), ici, louise, "ROLE_TS_USAGER"));
    }

    @Quand("une intervenante d'un autre établissement remet le plan de Louise")
    public void ailleursRemet() throws Exception {
        executer(intervenante(get(remise("")), etablissements.nouveau()));
    }

    @Alors("la remise répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("le document est un PDF « {}, non mis en cache")
    public void unPdf(String nom) {
        assertThat(reponse.getContentType()).isEqualTo(MediaType.APPLICATION_PDF_VALUE);
        assertThat(new String(reponse.getContentAsByteArray(), 0, 5, StandardCharsets.US_ASCII)).isEqualTo("%PDF-");
        assertThat(reponse.getHeader(HttpHeaders.CONTENT_DISPOSITION)).contains("attachment")
                .contains(nom.substring(0, nom.length() - 2));
        assertThat(reponse.getHeader(HttpHeaders.CACHE_CONTROL)).isEqualTo("no-store");
        assertThat(reponse.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    }

    @Alors("le document dit « {}")
    public void documentDit(String extrait) throws Exception {
        PdfReader lecteur = new PdfReader(reponse.getContentAsByteArray());
        StringBuilder texte = new StringBuilder();
        for (int page = 1; page <= lecteur.getNumberOfPages(); page++) {
            texte.append(new PdfTextExtractor(lecteur).getTextFromPage(page)).append(' ');
        }
        assertThat(texte.toString().replaceAll("\\s+", " ")).contains(extrait.substring(0, extrait.length() - 2));
    }

    @Alors("la remise est journalisée, Louise nommée")
    public void journalisee() {
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ? "
                + "and usager_id = ?::uuid and reussi", Long.class, ici.code(), "EXPORTER_LE_PLAN_REMIS_A_L_USAGER",
                louise)).isOne();
    }

    @Alors("le refus de la remise dit « {}")
    public void refus(String extrait) throws Exception {
        assertThat(JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8)).get("detail").asString())
                .contains(extrait.substring(0, extrait.length() - 2));
    }

    private String plans() {
        return "/api/plans-d-intervention/usagers/" + louise;
    }

    private String remise(String parametres) {
        return plans() + "/" + plan + "/remise" + parametres;
    }

    private String typeDePlan(String code) throws Exception {
        for (JsonNode valeur : lire(intervenante(get("/api/referentiels/type-de-plan"), ici))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("type de plan absent : " + code);
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete) throws Exception {
        MockHttpServletResponse lue = mvc.perform(requete).andReturn().getResponse();
        assertThat(lue.getStatus()).as(lue.getContentAsString(StandardCharsets.UTF_8)).isBetween(200, 299);
        return JSON.readTree(lue.getContentAsString(StandardCharsets.UTF_8));
    }

    private static MockHttpServletRequestBuilder intervenante(MockHttpServletRequestBuilder requete,
                                                              IdentifiantEtablissement etablissement) {
        return comme(requete, etablissement, INTERVENANTE, "ROLE_TS_INTERVENANT");
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete,
                                                       IdentifiantEtablissement etablissement, String utilisateur,
                                                       String role) {
        return requete.header("X-Telesoin-Utilisateur", utilisateur)
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", role)
                .contentType(MediaType.APPLICATION_JSON);
    }

    /** Un NAM valide et propre au scénario : la base refuse deux usagers au même NAM. */
    private static String nam() {
        String debut = "BDRP%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
