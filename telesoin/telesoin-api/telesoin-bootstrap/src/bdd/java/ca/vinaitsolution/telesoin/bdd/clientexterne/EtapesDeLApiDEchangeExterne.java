package ca.vinaitsolution.telesoin.bdd.clientexterne;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import ca.vinaitsolution.telesoin.apiexterne.PortailDEssai;
import ca.vinaitsolution.telesoin.bdd.ContexteDesScenarios;
import ca.vinaitsolution.telesoin.bdd.EtablissementsDEssai;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.infrastructure.securite.externe.EmetteurDeJetonsDEssai;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.nimbusds.jwt.JWTClaimsSet;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.UnaryOperator;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/**
 * Étapes de « API d'échange externe, de système à système, par jeton OAuth2 » (US-447, CE-01 à CE-08).
 *
 * <p>L'administration agit sous les en-têtes d'identité du profil {@code test-postgres}; le système du partenaire,
 * lui, ne présente qu'un jeton signé par l'émetteur d'essai des scénarios ({@link ContexteDesScenarios#EMETTEUR}) et,
 * pour la liaison au certificat, le certificat que le relais TLS simulé transmet en en-tête.
 */
public class EtapesDeLApiDEchangeExterne {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String RACINE = "/api/administration/clients-externes";

    private final MockMvc mvc;
    private final JdbcTemplate jdbc;
    private final EtablissementsDEssai etablissements;
    private final Map<String, String> reperes = new HashMap<>();
    private PortailDEssai portail;
    private PortailDEssai.Situation situation;
    private MockHttpServletResponse reponse;

    public EtapesDeLApiDEchangeExterne(MockMvc mvc, JdbcTemplate jdbc, CatalogueDesModules catalogue,
                                       DepotModulesDuTenant modules, DepotEtablissements registre) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.etablissements = new EtablissementsDEssai(catalogue, modules, registre);
    }

    @Etantdonné("un établissement neuf où la demande de Louise est orientée vers l'EÉSAD de la Côte, dont le compte de service est rattaché")
    public void etablissement() throws Exception {
        IdentifiantEtablissement ici = etablissements.nouveau();
        portail = new PortailDEssai(mvc, jdbc, ici);
        situation = portail.preparer();
        String intervenant = "essai.inf." + ici.code().toLowerCase();
        jdbc.update("insert into compte_utilisateur (identifiant, identifiant_metier, etablissement, nom_affichage, "
                + "empreinte_mot_de_passe, creee_a) values (?, ?, ?, ?, 'empreinte', ?)", intervenant, intervenant,
                ici.code(), intervenant, LocalDateTime.now(ZoneOffset.UTC));
        jdbc.update("insert into compte_role (compte, role) values (?, 'ROLE_TS_INTERVENANT')", intervenant);
        reperes.put("{client}", "partenaire-" + UUID.randomUUID());
        reperes.put("{compte}", situation.compteDeService());
        reperes.put("{compte-intervenant}", intervenant);
        reperes.put("{orientation}", situation.orientation());
    }

    @Etantdonné("le client enregistré avec les scopes {string} sans liaison au certificat")
    public void clientEnregistre(String scopes) throws Exception {
        enregistrer(scopes, false);
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
    }

    @Etantdonné("le client enregistré avec les scopes {string} avec liaison au certificat")
    public void clientLie(String scopes) throws Exception {
        enregistrer(scopes, true);
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(201);
    }

    @Quand("l'administration enregistre le client avec les scopes {string} sans liaison au certificat")
    public void enregistrerSansLiaison(String scopes) throws Exception {
        enregistrer(scopes, false);
    }

    @Quand("l'administration enregistre un client externe avec {string}")
    public void enregistrerAvec(String corps) throws Exception {
        executer(portail.comme(post(RACINE), PortailDEssai.ADMINISTRATION, "ROLE_TS_ADMINISTRATION")
                .content(remplacer(corps)));
    }

    @Quand("l'intervenante enregistre un client externe avec {string}")
    public void intervenanteEnregistre(String corps) throws Exception {
        executer(portail.comme(post(RACINE), PortailDEssai.INTERVENANTE, "ROLE_TS_INTERVENANT")
                .content(remplacer(corps)));
    }

    @Quand("l'administration consulte les clients externes")
    public void consulter() throws Exception {
        executer(portail.comme(get(RACINE), PortailDEssai.ADMINISTRATION, "ROLE_TS_ADMINISTRATION"));
    }

    @Quand("l'administration révoque le client avec le motif {string}")
    public void revoquer(String motif) throws Exception {
        executer(portail.comme(post(RACINE + "/" + reperes.get("{identifiant}") + "/revocation"),
                PortailDEssai.ADMINISTRATION, "ROLE_TS_ADMINISTRATION").content(JSON.writeValueAsString(
                Map.of("motif", motif))));
    }

    @Quand("le système du partenaire appelle {string} sans jeton")
    public void sansJeton(String adresse) throws Exception {
        executer(get(adresse));
    }

    @Quand("le système du partenaire appelle {string} avec un jeton {string} au scope {string}")
    public void avecUnJeton(String adresse, String nature, String scopes) throws Exception {
        executer(get(adresse).header("Authorization", "Bearer " + jeton(nature, scopes)));
    }

    @Quand("le compte de service appelle {string} avec les en-têtes d'identité de développement")
    public void entetesDeDeveloppement(String adresse) throws Exception {
        executer(portail.comme(get(adresse), situation.compteDeService(), "ROLE_TS_PARTENAIRE"));
    }

    @Quand("le système du partenaire accepte l'orientation avec un jeton au scope {string}")
    public void accepter(String scopes) throws Exception {
        executer(post("/api/externe/v1/orientations/" + situation.orientation() + "/reponse")
                .header("Authorization", "Bearer " + jeton("valide", scopes))
                .contentType(MediaType.APPLICATION_JSON).content("{\"statut\":\"ACCEPTEE\"}"));
    }

    @Quand("le système du partenaire appelle {string} avec un jeton lié au certificat qu'il présente")
    public void jetonLie(String adresse) throws Exception {
        executer(get(adresse).header("Authorization", "Bearer " + ContexteDesScenarios.EMETTEUR.jetonLie(
                        reperes.get("{client}"), "telesoin.demandes.lire", EmetteurDeJetonsDEssai.EMPREINTE_DU_CERTIFICAT))
                .header(ContexteDesScenarios.EN_TETE_DU_CERTIFICAT, EmetteurDeJetonsDEssai.certificatEncodePourLUrl()));
    }

    @Quand("le système du partenaire appelle {string} avec un jeton lié à un autre certificat que celui qu'il présente")
    public void jetonLieAilleurs(String adresse) throws Exception {
        executer(get(adresse).header("Authorization", "Bearer " + ContexteDesScenarios.EMETTEUR.jetonLie(
                        reperes.get("{client}"), "telesoin.demandes.lire", "AAAA" + UUID.randomUUID()))
                .header(ContexteDesScenarios.EN_TETE_DU_CERTIFICAT, EmetteurDeJetonsDEssai.certificatEncodePourLUrl()));
    }

    @Alors("l'API externe répond {int}")
    public void statut(int attendu) throws Exception {
        assertThat(reponse.getStatus()).as(corps()).isEqualTo(attendu);
    }

    @Et("la réponse de l'API externe contient {string}")
    public void contient(String texte) throws Exception {
        assertThat(corps()).contains(remplacer(texte));
    }

    @Et("la réponse demande un jeton porteur")
    public void demandeUnJeton() throws Exception {
        assertThat(reponse.getHeader("WWW-Authenticate")).startsWith("Bearer");
        assertThat(reponse.getContentType()).startsWith("application/problem+json");
        assertThat(corps()).contains("Authorization");
    }

    @Et("la réponse dit que le scope est insuffisant")
    public void scopeInsuffisant() {
        assertThat(reponse.getHeader("WWW-Authenticate")).contains("insufficient_scope");
    }

    @Et("un mandat est confié au compte de service")
    public void mandatConfie() {
        List<String> acceptants = jdbc.queryForList("select accepte_par from mandat_partenaire where etablissement = ?",
                String.class, situation.etablissement().code());
        assertThat(acceptants).containsExactly(situation.compteDeService());
    }

    @Alors("le journal de l'établissement consigne {string}")
    public void journal(String fin) {
        List<String> precisions = jdbc.queryForList("select precision_de_l_acte from journal_utilisation "
                + "where etablissement = ? and acte = 'APPELER_L_API_EXTERNE'", String.class,
                situation.etablissement().code());
        assertThat(precisions).anyMatch(precision -> precision.startsWith("client " + reperes.get("{client}"))
                && precision.endsWith(fin));
    }

    private void enregistrer(String scopes, boolean liaison) throws Exception {
        executer(portail.comme(post(RACINE), PortailDEssai.ADMINISTRATION, "ROLE_TS_ADMINISTRATION")
                .content(JSON.writeValueAsString(Map.of("identifiantDeClient", reperes.get("{client}"),
                        "compte", situation.compteDeService(), "scopes", List.of(scopes.split(" ")),
                        "liaisonAuCertificat", liaison))));
        if (reponse.getStatus() == 201) {
            reperes.put("{identifiant}", JSON.readTree(corps()).get("identifiant").asString());
        }
    }

    /** Un jeton de l'émetteur des scénarios pour le client du scénario, valide ou altéré selon sa nature. */
    private String jeton(String nature, String scopes) {
        Instant maintenant = Instant.now();
        UnaryOperator<JWTClaimsSet.Builder> alteration = switch (nature) {
            case "valide" -> UnaryOperator.identity();
            case "d'une autre audience" -> r -> r.audience("autre-api");
            case "expiré" -> r -> r.issueTime(Date.from(maintenant.minus(Duration.ofMinutes(10))))
                    .expirationTime(Date.from(maintenant.minus(Duration.ofMinutes(5))));
            case "de trois heures" -> r -> r.expirationTime(Date.from(maintenant.plus(Duration.ofHours(3))));
            case "d'un client inconnu" -> r -> r.claim("azp", "inconnu-" + UUID.randomUUID());
            default -> throw new IllegalArgumentException("Nature de jeton non prévue : " + nature);
        };
        return ContexteDesScenarios.EMETTEUR.jeton(reperes.get("{client}"), scopes, alteration);
    }

    private String remplacer(String texte) {
        String resultat = texte;
        for (Map.Entry<String, String> repere : reperes.entrySet()) {
            resultat = resultat.replace(repere.getKey(), repere.getValue());
        }
        return resultat;
    }

    private void executer(MockHttpServletRequestBuilder requete) throws Exception {
        reponse = mvc.perform(requete).andReturn().getResponse();
    }

    private String corps() throws Exception {
        return reponse.getContentAsString(StandardCharsets.UTF_8);
    }
}
