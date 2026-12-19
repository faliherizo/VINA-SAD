package ca.vinaitsolution.telesoin.bdd.demandes;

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
import java.time.Duration;
import java.time.Instant;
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
 * Étapes de « Point d'entrée des demandes de services » (US-401, CE-01 à CE-05).
 *
 * <p>Les requêtes portent l'identité par les en-têtes du profil {@code test-postgres}, comme les essais
 * {@code *SurPostgresTest} : la chaîne de sécurité, les permissions et le cloisonnement sont ceux de
 * l'application.
 */
public class EtapesDuPointDEntreeDesDemandes {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String INTERVENANTE = "essai.role_ts_intervenant";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private IdentifiantEtablissement ici;
    private String usager;
    private final Map<String, UUID> equipes = new java.util.HashMap<>();
    private String demande;
    private MockHttpServletResponse reponse;

    public EtapesDuPointDEntreeDesDemandes(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                           DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf avec l'usagère {string} et l'équipe {string}")
    public void etablissementNeuf(String nomComplet, String equipe) throws Exception {
        ici = etablissements.nouveau();
        String[] parties = nomComplet.split(" ", 2);
        usager = lire(comme(post("/api/registre-usagers"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(Map.of("nam", nam(), "nom", parties[1], "prenom", parties[0],
                        "dateDeNaissance", "1948-03-12", "telephone", "418-555-0148"))))
                .get("identifiant").asString();
        UUID identifiant = UUID.randomUUID();
        jdbc.update("insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active) "
                + "values (?, ?, 'CLSC', ?, true)", identifiant, ici.code(), "Soutien à domicile " + equipe);
        jdbc.update("insert into equipe_membre (equipe_id, identifiant_utilisateur) values (?, ?)", identifiant,
                INTERVENANTE);
        equipes.put(equipe, identifiant);
    }

    @Etantdonné("une demande reçue pour l'équipe {string}")
    public void demandeRecue(String equipe) throws Exception {
        recevoir(equipe);
        assertThat(reponse.getStatus()).isEqualTo(201);
    }

    @Quand("l'inscription reçoit une demande pour l'équipe {string}")
    public void recevoir(String equipe) throws Exception {
        Map<String, Object> commande = Map.of("usager", usager,
                "service", valeur("service-offert", "SOINS_INFIRMIERS"),
                "provenance", valeur("provenance-de-demande", "CENTRE_HOSPITALIER"),
                "priorite", valeur("priorite-de-demande", "REGULIERE"), "objet", "Soins de plaie",
                "equipe", equipes.get(equipe).toString(),
                "recueA", Instant.now().minus(Duration.ofDays(1)).toString());
        executer(comme(post("/api/demandes"), ici, "essai.inscription", "ROLE_TS_INSCRIPTION")
                .content(JSON.writeValueAsString(commande)));
        if (reponse.getStatus() == 201) {
            demande = corps().get("identifiant").asString();
        }
    }

    @Quand("l'intervenante consulte la file de travail")
    public void file() throws Exception {
        executer(intervenante(get("/api/demandes"), ici));
    }

    @Quand("l'intervenante emprunte la transition {string}")
    public void intervenanteTransite(String transition) throws Exception {
        executer(intervenante(post("/api/demandes/" + demande + "/transitions"), ici)
                .content(JSON.writeValueAsString(Map.of("transition", transition))));
    }

    @Quand("l'inscription emprunte la transition {string}")
    public void inscriptionTransite(String transition) throws Exception {
        executer(comme(post("/api/demandes/" + demande + "/transitions"), ici, "essai.inscription",
                "ROLE_TS_INSCRIPTION").content(JSON.writeValueAsString(Map.of("transition", transition))));
    }

    @Quand("une intervenante d'un autre établissement consulte la demande")
    public void autreEtablissement() throws Exception {
        executer(intervenante(get("/api/demandes/" + demande), etablissements.nouveau()));
    }

    @Alors("la réponse a le statut {int}")
    public void statut(int attendu) {
        assertThat(reponse.getStatus()).as(reponse::getErrorMessage).isEqualTo(attendu);
    }

    @Alors("la demande est à l'état « {word} »")
    public void etatSimple(String libelle) throws Exception {
        etat(libelle);
    }

    @Alors("la demande est à l'état « {word} {word} {word} »")
    public void etatEnTroisMots(String un, String deux, String trois) throws Exception {
        etat(un + " " + deux + " " + trois);
    }

    @Alors("la file compte {int} demande(s)")
    public void taille(int nombre) throws Exception {
        assertThat(corps().get("total").asInt()).isEqualTo(nombre);
    }

    private void etat(String libelle) throws Exception {
        JsonNode lu = lire(intervenante(get("/api/demandes/" + demande), ici));
        assertThat(lu.get("demande").get("libelleEtat").asString()).isEqualTo(libelle);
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

    private String valeur(String type, String code) throws Exception {
        for (JsonNode valeur : lire(intervenante(get("/api/referentiels/" + type), ici))) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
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
        String debut = "BDDS%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }
}
