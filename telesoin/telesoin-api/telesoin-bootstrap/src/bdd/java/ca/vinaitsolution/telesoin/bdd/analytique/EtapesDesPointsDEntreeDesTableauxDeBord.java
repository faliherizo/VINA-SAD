package ca.vinaitsolution.telesoin.bdd.analytique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.analytique.ActivationAnalytique;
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
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « Points d'entrée des tableaux de bord graphiques » (US-530, CE-01 à CE-11), dans l'application démarrée
 * sur PostgreSQL : l'identité passe par les en-têtes du profil {@code test-postgres} (ADR-0139).
 */
public class EtapesDesPointsDEntreeDesTableauxDeBord {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String RACINE = "/api/rapports/analytique";
    private static final String PAR_ETAT = """
            {"vue":"demandes","type":"BARRES","mesure":{"agregat":"COMPTE"},"regroupement":{"colonne":"etat"}}""";
    private static final String TOTAL = """
            {"vue":"demandes","type":"INDICATEUR","mesure":{"agregat":"COMPTE"}}""";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final ConsulterLesReferentiels referentiels;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private MockHttpServletResponse reponse;
    private String tableau;

    public EtapesDesPointsDEntreeDesTableauxDeBord(MockMvc mvc, JdbcTemplate jdbc,
                                                   ConsulterLesReferentiels referentiels,
                                                   CatalogueDesModules catalogue, DepotModulesDuTenant modules,
                                                   DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.referentiels = referentiels;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement aux tableaux de bord avec deux demandes reçues")
    public void etablissement() {
        ici = etablissements.nouveau();
        for (int demande = 0; demande < 2; demande++) {
            jdbc.update("insert into demande_service (identifiant, etablissement, usager_id, service_valeur_id, "
                            + "provenance_valeur_id, priorite_valeur_id, objet, recue_a, equipe_id, etat, nature, "
                            + "version_du_cycle) values (?, ?, ?, ?, ?, ?, 'Soins de plaie', ?, ?, 'RECUE', 'NOUVELLE', 1)",
                    UUID.randomUUID(), ici.code(), UUID.randomUUID(), valeur("service-offert"),
                    valeur("provenance-de-demande"), valeur("priorite-de-demande"),
                    Timestamp.valueOf(LocalDateTime.ofInstant(Instant.parse("2026-11-20T14:00:00Z"), ZoneOffset.UTC)),
                    UUID.randomUUID());
        }
    }

    @Etantdonné("ses tableaux de bord sont activés")
    public void actives() {
        activer(ici);
    }

    private void activer(IdentifiantEtablissement etablissement) {
        jdbc.update("insert into parametre_etablissement (etablissement, module_cle, cle, saisie_a, valeur, effectif_du, "
                        + "auteur) values (?, ?, ?, ?, 'true', ?, 'essai')", etablissement.code(),
                ActivationAnalytique.MODULE, ActivationAnalytique.CONSTRUCTEUR, Timestamp.from(Instant.now()),
                Date.valueOf(LocalDate.of(2020, 1, 1)));
    }

    @Quand("le pilote demande des barres des demandes par {string}")
    public void barres(String colonne) throws Exception {
        executer(pilote(post(RACINE + "/graphique"), ici).content(PAR_ETAT.replace("\"etat\"", '"' + colonne + '"')));
    }

    @Quand("le pilote demande l'indicateur du nombre de demandes")
    public void indicateur() throws Exception {
        executer(pilote(post(RACINE + "/graphique"), ici).content(TOTAL));
    }

    @Quand("le pilote demande un graphique sans mesure")
    public void sansMesure() throws Exception {
        executer(pilote(post(RACINE + "/graphique"), ici).content("{\"vue\":\"demandes\",\"type\":\"INDICATEUR\"}"));
    }

    @Quand("le pilote demande un graphique de type {string}")
    public void typeInconnu(String type) throws Exception {
        executer(pilote(post(RACINE + "/graphique"), ici).content(TOTAL.replace("INDICATEUR", type)));
    }

    @Quand("une intervenante demande des barres des demandes par {string}")
    public void intervenante(String colonne) throws Exception {
        executer(comme(post(RACINE + "/graphique"), ici, "essai.role_ts_intervenant", "ROLE_TS_INTERVENANT")
                .content(PAR_ETAT));
    }

    @Quand("le pilote enregistre le tableau « Suivi »")
    public void enregistre() throws Exception {
        executer(pilote(post(RACINE + "/tableaux-de-bord"), ici).content(contenu("Suivi")));
    }

    @Etantdonné("le pilote a enregistré le tableau « Suivi »")
    public void aEnregistre() throws Exception {
        enregistre();
        servi(201);
        tableau = corps().get("identifiant").asString();
    }

    @Quand("le pilote renomme ce tableau « {}»")
    public void renomme(String nom) throws Exception {
        executer(pilote(put(RACINE + "/tableaux-de-bord/" + tableau), ici).content(contenu(nom.strip())));
    }

    @Quand("le pilote d'un autre établissement supprime ce tableau")
    public void autreSupprime() throws Exception {
        // L'autre établissement a lui aussi activé le constructeur : sans quoi la garde du module (403, ADR-0139)
        // répondrait avant le cloisonnement, et l'essai ne dirait rien de ce qu'il apprend de la ressource de A.
        IdentifiantEtablissement ailleurs = etablissements.nouveau();
        activer(ailleurs);
        executer(pilote(delete(RACINE + "/tableaux-de-bord/" + tableau), ailleurs));
    }

    @Quand("le pilote supprime ce tableau")
    public void supprime() throws Exception {
        executer(pilote(delete(RACINE + "/tableaux-de-bord/" + tableau), ici));
    }

    @Alors("le serveur des tableaux répond {int}")
    public void servi(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(reponse.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(attendu);
    }

    @Alors("le graphique a une barre {string} de {int}")
    public void barre(String etiquette, int valeur) throws Exception {
        JsonNode points = corps().get("points");
        assertThat(points).hasSize(1);
        assertThat(points.get(0).get("etiquette").asString()).isEqualTo(etiquette);
        assertThat(points.get(0).get("valeur").asInt()).isEqualTo(valeur);
    }

    @Alors("l'indicateur vaut {int}")
    public void indicateurVaut(int valeur) throws Exception {
        assertThat(corps().get("type").asString()).isEqualTo("INDICATEUR");
        assertThat(corps().get("points").get(0).get("valeur").asInt()).isEqualTo(valeur);
    }

    @Alors("le refus des tableaux dit {string}")
    public void refus(String texte) throws Exception {
        assertThat(corps().get("detail").asString()).contains(texte);
    }

    @Alors("la liste des tableaux contient « {}» avec {int} tuiles")
    public void liste(String nom, int tuiles) throws Exception {
        executer(pilote(get(RACINE + "/tableaux-de-bord"), ici));
        servi(200);
        JsonNode liste = corps();
        assertThat(liste).hasSize(1);
        assertThat(liste.get(0).get("nom").asString()).isEqualTo(nom.strip());
        assertThat(liste.get(0).get("tuiles")).hasSize(tuiles);
    }

    @Alors("la liste des tableaux est vide")
    public void listeVide() throws Exception {
        executer(pilote(get(RACINE + "/tableaux-de-bord"), ici));
        servi(200);
        assertThat(corps()).isEmpty();
    }

    @Alors("le journal de l'établissement porte l'acte {string}")
    public void journal(String acte) {
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? and acte = ?",
                Integer.class, ici.code(), acte)).isPositive();
    }

    private static String contenu(String nom) {
        return """
                {"nom":"%s","partage":"PERSONNELLE","tuiles":[{"titre":"Par état","graphique":%s},
                 {"titre":"Total","graphique":%s}]}""".formatted(nom, PAR_ETAT, TOTAL);
    }

    private UUID valeur(String type) {
        return referentiels.referentiel(ici, type).valeurs().getFirst().id().valeur();
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private JsonNode corps() throws Exception {
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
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
