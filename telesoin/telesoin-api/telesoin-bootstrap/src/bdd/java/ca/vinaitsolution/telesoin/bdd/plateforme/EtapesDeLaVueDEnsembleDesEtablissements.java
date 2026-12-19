package ca.vinaitsolution.telesoin.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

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
import java.util.Locale;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Étapes de la vue d'ensemble des établissements pour l'exploitation (US-587, ADR-0190). */
public class EtapesDeLaVueDEnsembleDesEtablissements {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String REGISTRE = "/api/exploitation/etablissements";
    private static final String VUE = "/api/exploitation/vue-d-ensemble";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final String exploitant = "exploitant." + UUID.randomUUID().toString().substring(0, 8);
    private IdentifiantEtablissement hote;
    private String code;
    private MockHttpServletResponse reponse;

    public EtapesDeLaVueDEnsembleDesEtablissements(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                                   DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement suivi par l'exploitation, plafonné à {int} licences avec alerte à {int} %")
    public void plafonne(int plafond, int seuil) throws Exception {
        inscrire(false);
        exiger(mvc.perform(en(put(REGISTRE + "/" + code + "/contrat"), exploitant, "ROLE_TS_SUPER_ADMIN").content("""
                {"lot":"Lot 1","debut":"2026-04-01","fin":"2030-03-31","optionsPrevues":1,
                 "plafondDeLicences":%d,"seuilDAlerte":%d,"regionDHebergement":"Canada — Québec"}"""
                .formatted(plafond, seuil))).andReturn().getResponse(), 200);
    }

    @Etantdonné("un établissement suivi par l'exploitation, inscrit en préparation")
    public void enPreparation() throws Exception {
        inscrire(true);
    }

    @Etantdonné("son administratrice est ouverte")
    public void administratrice() throws Exception {
        exiger(mvc.perform(en(post(REGISTRE + "/" + code + "/administrateurs"), exploitant, "ROLE_TS_SUPER_ADMIN")
                .content("""
                        {"identifiant":"admin.%s","nomAffichage":"Administration","motDePasseProvisoire":"un-mot-de-passe-long"}"""
                        .formatted(code.toLowerCase(Locale.ROOT)))).andReturn().getResponse(), 201);
    }

    @Etantdonné("une intervenante de cet établissement signale un incident de service")
    public void incident() throws Exception {
        exiger(mvc.perform(post("/api/soutien/demandes").contentType(MediaType.APPLICATION_JSON)
                .header("X-Telesoin-Utilisateur", "intervenante.bdd").header("X-Telesoin-Etablissement", code)
                .header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT").content("""
                        {"categorie": "INCIDENT", "objet": "Visioconférence coupée",
                         "description": "Les appels se coupent après une minute.", "graviteDeclaree": "P2"}"""))
                .andReturn().getResponse(), 201);
    }

    @Quand("l'exploitation lit la vue d'ensemble pour cet établissement")
    public void lire() throws Exception {
        reponse = mvc.perform(en(get(VUE).param("recherche", code), exploitant, "ROLE_TS_SUPER_ADMIN")).andReturn()
                .getResponse();
    }

    @Quand("l'exploitation lit la vue d'ensemble pour cet établissement à l'état {string}")
    public void lireALEtat(String etat) throws Exception {
        reponse = mvc.perform(en(get(VUE).param("recherche", code).param("etat", etat), exploitant,
                "ROLE_TS_SUPER_ADMIN")).andReturn().getResponse();
    }

    @Quand("l'exploitation exporte la vue d'ensemble pour cet établissement")
    public void exporter() throws Exception {
        reponse = mvc.perform(en(get(VUE + "/export").param("recherche", code), exploitant, "ROLE_TS_SUPER_ADMIN"))
                .andReturn().getResponse();
    }

    @Quand("l'administration d'un établissement lit la vue d'ensemble")
    public void administrationLit() throws Exception {
        reponse = mvc.perform(en(get(VUE), "admin.bdd", "ROLE_TS_ADMINISTRATION")).andReturn().getResponse();
    }

    @Quand("l'exploitation lit la vue d'ensemble à l'état {string}")
    public void etatInconnu(String etat) throws Exception {
        reponse = mvc.perform(en(get(VUE).param("etat", etat), exploitant, "ROLE_TS_SUPER_ADMIN")).andReturn()
                .getResponse();
    }

    @Quand("l'exploitation cherche dans la vue d'ensemble un texte de {int} caractères")
    public void rechercheLongue(int longueur) throws Exception {
        reponse = mvc.perform(en(get(VUE).param("recherche", "a".repeat(longueur)), exploitant,
                "ROLE_TS_SUPER_ADMIN")).andReturn().getResponse();
    }

    @Alors("la réponse de la vue d'ensemble est {int}")
    public void statut(int attendu) {
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(attendu);
    }

    @Alors("sa ligne dit l'état {string}, {int} licence utilisée sur {int}, en alerte")
    public void licences(String etat, int utilisees, int plafond) throws Exception {
        JsonNode ligne = seuleLigne();
        assertThat(ligne.get("etat").asString()).isEqualTo(etat);
        assertThat(ligne.at("/licences/utilisees").asInt()).isEqualTo(utilisees);
        assertThat(ligne.at("/licences/plafond").asInt()).isEqualTo(plafond);
        assertThat(ligne.at("/licences/enAlerte").asBoolean()).isTrue();
    }

    @Alors("sa ligne compte {int} administrateur actif et un dernier incident {string} non résolu")
    public void administrateursEtIncident(int administrateurs, String categorie) throws Exception {
        JsonNode ligne = seuleLigne();
        assertThat(ligne.get("administrateursActifs").asInt()).isEqualTo(administrateurs);
        assertThat(ligne.at("/dernierIncident/categorie").asString()).isEqualTo(categorie);
        assertThat(ligne.at("/dernierIncident/numero").asString()).matches("SOU-\\d{4}-\\d{6}");
        assertThat(ligne.at("/dernierIncident/resolu").asBoolean()).isFalse();
        assertThat(corps()).as("aucun texte saisi par le demandeur").doesNotContain("Visioconférence");
    }

    @Alors("seule sa ligne est retenue, sans plafond, sans administrateur actif ni incident")
    public void enPreparationRetenu() throws Exception {
        JsonNode ligne = seuleLigne();
        assertThat(ligne.get("etat").asString()).isEqualTo("EN_PREPARATION");
        assertThat(absent(ligne.at("/licences/plafond"))).as(corps()).isTrue();
        assertThat(ligne.get("administrateursActifs").asInt()).isZero();
        assertThat(absent(ligne.at("/dernierIncident"))).as(corps()).isTrue();
    }

    @Alors("l'export est un CSV dont l'en-tête commence par {string} et qui compte sa ligne")
    public void csv(String entete) {
        assertThat(reponse.getContentType()).startsWith("text/csv");
        String[] lignes = corps().split("\r\n");
        assertThat(lignes[0]).startsWith(entete);
        assertThat(lignes).hasSize(2);
        assertThat(lignes[1]).startsWith(code + ",");
    }

    @Alors("la consultation de la vue d'ensemble est journalisée")
    public void journalisee() {
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where auteur = ? "
                + "and acte = 'CONSULTER_LA_VUE_D_ENSEMBLE_DES_ETABLISSEMENTS' and reussi", Long.class, exploitant))
                .isOne();
    }

    /* Le serveur omet les valeurs nulles : une valeur absente ou nulle ne dit rien. */
    private static boolean absent(JsonNode valeur) {
        return valeur.isMissingNode() || valeur.isNull();
    }

    private JsonNode seuleLigne() throws Exception {
        JsonNode vue = JSON.readTree(corps());
        assertThat(vue.get("retenus").asInt()).as(corps()).isOne();
        return vue.get("lignes").get(0);
    }

    private void inscrire(boolean enPreparation) throws Exception {
        code = "V-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        exiger(mvc.perform(en(post(REGISTRE), exploitant, "ROLE_TS_SUPER_ADMIN").content(
                "{\"code\":\"%s\",\"nom\":\"Établissement %s\",\"enPreparation\":%s}".formatted(code, code,
                        enPreparation))).andReturn().getResponse(), 201);
    }

    private String corps() {
        try {
            return reponse.getContentAsString(StandardCharsets.UTF_8);
        } catch (java.io.UnsupportedEncodingException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static void exiger(MockHttpServletResponse obtenue, int statut) throws Exception {
        assertThat(obtenue.getStatus()).as(obtenue.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(statut);
    }

    private MockHttpServletRequestBuilder en(MockHttpServletRequestBuilder requete, String utilisateur, String role) {
        if (hote == null) {
            hote = etablissements.nouveau();
        }
        return requete.header("X-Telesoin-Utilisateur", utilisateur).header("X-Telesoin-Etablissement", hote.code())
                .header("X-Telesoin-Roles", role).contentType(MediaType.APPLICATION_JSON);
    }
}
