package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.debit.FiltreDeQuota;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp.SimulateurPlateformeVhp;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp.SimulateurPlateformeVhp.Panne;
import ca.vinaitsolution.telesoin.infrastructure.securite.FiltreDuModuleVhp;
import ca.vinaitsolution.telesoin.infrastructure.securite.FiltreIdentite;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import jakarta.servlet.Filter;
import jakarta.servlet.http.Cookie;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.server.resource.web.authentication.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

/**
 * Télésoin branché à VHP, application démarrée : l'établissement SQ-CN relève d'un tenant, SQ-AT non. Le compte
 * d'exploitation de la démonstration est hébergé à SQ-CN : il est donc l'épreuve la plus dure de sa propre dispense.
 */
@EssaiDIntegration
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:telesoin-vhp;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;"
                + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
        "telesoin.vhp.client=" + SimulateurPlateformeVhp.CLIENT,
        "telesoin.vhp.client-secret=" + SimulateurPlateformeVhp.SECRET,
        "telesoin.vhp.rattachements=SQ-CN=0d5f3c52-8c44-4a43-9d0e-2f6f0f6f1a01",
        "telesoin.vhp.cache=PT0.001S",
        "telesoin.vhp.manifeste-delai-ms=200",
        "telesoin.quota.compte-requetes=1000000"})
@AutoConfigureMockMvc
@ActiveProfiles("dev")
@DisplayName("Accès contrôlé par la plateforme VHP, de bout en bout (US-639, ADR-0271)")
class ModuleVhpHttpTest {

    private static final LocataireVhp TENANT =
            new LocataireVhp(UUID.fromString("0d5f3c52-8c44-4a43-9d0e-2f6f0f6f1a01"));
    private static final String INACTIF = "erreur.module-vhp-inactif";
    private static final String INVERIFIABLE = "erreur.module-vhp-inverifiable";
    private static final SimulateurPlateformeVhp PLATEFORME = new SimulateurPlateformeVhp();
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    @Autowired
    private MockMvc mvc;
    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping adresses;
    @Autowired
    private List<SecurityFilterChain> chaines;
    @Autowired
    private DepotComptes comptes;
    @Autowired
    private EmpreinteMotDePasse empreintes;

    @DynamicPropertySource
    static void plateforme(DynamicPropertyRegistry reglages) {
        reglages.add("telesoin.vhp.plateforme-url", PLATEFORME::adresse);
        reglages.add("telesoin.vhp.emetteur", PLATEFORME::emetteur);
    }

    @AfterAll
    static void arreter() {
        PLATEFORME.close();
    }

    @BeforeEach
    void preparer() throws Exception {
        PLATEFORME.panne(Panne.AUCUNE);
        PLATEFORME.activer(TENANT);
        expirer();
    }

    /** L'état gardé une milliseconde : il faut qu'elle passe. */
    private static void expirer() throws InterruptedException {
        Thread.sleep(5);
    }

    private static void desactiver() throws InterruptedException {
        PLATEFORME.desactiver(TENANT);
        expirer();
    }

    private static void enPanne() throws InterruptedException {
        PLATEFORME.panne(Panne.SERVEUR_EN_PANNE);
        Thread.sleep(5);
    }

    private MvcResult seConnecter(String identifiant) throws Exception {
        return mvc.perform(post("/api/session").contentType(MediaType.APPLICATION_JSON).content("""
                {"identifiant":"%s","motDePasse":"Telesoin2026!"}""".formatted(identifiant))).andReturn();
    }

    private MockHttpSession session(String identifiant) throws Exception {
        MvcResult ouverture = seConnecter(identifiant);
        assertThat(ouverture.getResponse().getStatus()).as(identifiant).isEqualTo(200);
        return (MockHttpSession) ouverture.getRequest().getSession(false);
    }

    private static MockHttpServletRequestBuilder intervenant(MockHttpServletRequestBuilder requete) {
        return requete.header("X-Telesoin-Utilisateur", "inf.tremblay").header("X-Telesoin-Etablissement", "SQ-CN")
                .header("X-Telesoin-Roles", "ROLE_TS_INTERVENANT");
    }

    private static String code(MockHttpServletResponse reponse) throws Exception {
        String corps = reponse.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        return corps.startsWith("{") ? JSON.readTree(corps).path("code").asString() : "";
    }

    @Test
    @DisplayName("le module actif, l'établissement rattaché travaille comme avant")
    void actif() throws Exception {
        MockHttpSession session = session("inf.tremblay");

        assertThat(mvc.perform(get("/api/session").session(session)).andReturn().getResponse().getStatus())
                .isEqualTo(200);
    }

    @Test
    @DisplayName("le module désactivé, la connexion est refusée avec sa raison, et la session déjà ouverte aussi")
    void desactive() throws Exception {
        MockHttpSession session = session("inf.tremblay");
        desactiver();

        MockHttpServletResponse connexion = seConnecter("inf.tremblay").getResponse();
        assertThat(connexion.getStatus()).isEqualTo(403);
        JsonNode probleme = JSON.readTree(connexion.getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
        assertThat(probleme.path("code").asString()).isEqualTo(INACTIF);
        assertThat(probleme.path("title").asString()).isEqualTo("Module non activé");
        assertThat(probleme.path("detail").asString()).contains("administration de votre établissement");

        MockHttpServletResponse requete = mvc.perform(get("/api/session").session(session)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "en")).andReturn().getResponse();
        assertThat(requete.getStatus()).isEqualTo(403);
        assertThat(requete.getContentAsString()).contains("is not enabled for your establishment");
        assertThat(session.isInvalid()).as("la session n'est pas fermée : réactivé, le travail reprend").isFalse();

        PLATEFORME.activer(TENANT);
        expirer();
        assertThat(mvc.perform(get("/api/session").session(session)).andReturn().getResponse().getStatus())
                .isEqualTo(200);
    }

    @Test
    @DisplayName("une plateforme en panne refuse, et dit de réessayer (503, Retry-After)")
    void panne() throws Exception {
        enPanne();

        MockHttpServletResponse reponse = seConnecter("inf.tremblay").getResponse();
        assertThat(reponse.getStatus()).isEqualTo(503);
        assertThat(reponse.getHeader(HttpHeaders.RETRY_AFTER)).isEqualTo("60");
        assertThat(code(reponse)).isEqualTo(INVERIFIABLE);
    }

    @Test
    @DisplayName("un mauvais mot de passe reste un mauvais mot de passe : le refus de VHP ne dit rien à un inconnu")
    void mauvaisMotDePasse() throws Exception {
        desactiver();

        MockHttpServletResponse reponse = mvc.perform(post("/api/session").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"identifiant":"inf.tremblay","motDePasse":"faux"}""")).andReturn().getResponse();
        assertThat(reponse.getStatus()).isEqualTo(401);
        assertThat(code(reponse)).isEmpty();
    }

    @Test
    @DisplayName("un établissement non rattaché n'est touché ni par la désactivation ni par la panne")
    void nonRattache() throws Exception {
        desactiver();
        enPanne();
        int lectures = PLATEFORME.lectures();

        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture("inf.abitibi.essai", null,
                new IdentifiantEtablissement("SQ-AT"), "Infirmière d'essai", Set.of(Role.ROLE_TS_INTERVENANT),
                empreintes.calculer("Telesoin2026!"), false), Instant.parse("2026-12-15T09:00:00Z")));
        MockHttpSession session = session("inf.abitibi.essai");
        assertThat(mvc.perform(get("/api/session").session(session)).andReturn().getResponse().getStatus())
                .isEqualTo(200);
        assertThat(PLATEFORME.lectures()).isEqualTo(lectures);
    }

    @Test
    @DisplayName("le compte d'exploitation, hébergé dans l'établissement rattaché, se connecte et agit pendant la panne")
    void exploitation() throws Exception {
        MockHttpSession refusee = session("inf.tremblay");
        enPanne();

        // Même depuis un navigateur qui tient une session refusée.
        MvcResult ouverture = mvc.perform(post("/api/session").session(refusee).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"identifiant":"exploitation","motDePasse":"Telesoin2026!"}""")).andReturn();
        assertThat(ouverture.getResponse().getStatus()).isEqualTo(200);
        MockHttpSession session = (MockHttpSession) ouverture.getRequest().getSession(false);
        assertThat(mvc.perform(get("/api/exploitation/etablissements").session(session)).andReturn().getResponse()
                .getStatus()).isEqualTo(200);
    }

    @Test
    @DisplayName("une session refusée peut se fermer")
    void fermeture() throws Exception {
        MvcResult ouverture = seConnecter("inf.tremblay");
        String jeton = JSON.readTree(ouverture.getResponse().getContentAsString()).path("jetonAntiRejeu").asString();
        MockHttpSession session = (MockHttpSession) ouverture.getRequest().getSession(false);
        desactiver();

        assertThat(mvc.perform(delete("/api/session").session(session).header("X-XSRF-TOKEN", jeton)
                .cookie(new Cookie("XSRF-TOKEN", jeton))).andReturn().getResponse().getStatus())
                .isLessThan(400);
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    @DisplayName("aucune adresse de l'API ne sert l'établissement refusé, sauf la porte de connexion")
    void aucuneAdresseNEchappe() throws Exception {
        desactiver();
        List<String> servies = new ArrayList<>();
        int eprouvees = 0;
        for (var adresse : adresses.getHandlerMethods().keySet()) {
            for (String patron : adresse.getPatternValues()) {
                for (RequestMethod methode : adresse.getMethodsCondition().getMethods()) {
                    // Chaînes à part, où l'en-tête d'identité ne vaut rien : voir toutesLesChaines.
                    if (!patron.startsWith("/api/externe/") && !patron.startsWith("/api/supervision/alertmanager")) {
                        eprouvees++;
                        if (!refusee(methode, patron)) {
                            servies.add(methode + " " + patron);
                        }
                    }
                }
            }
        }
        assertThat(eprouvees).isGreaterThan(300);
        assertThat(servies).containsExactlyInAnyOrder("POST /api/session", "DELETE /api/session",
                "POST /api/session/second-facteur", "GET /api/session/federation",
                "GET /api/session/federation/depart", "GET /api/session/federation/retour",
                "GET /api/session/identite-numerique", "GET /api/session/identite-numerique/depart",
                "GET /api/session/identite-numerique/retour", "GET /api/interface/libelles/connexion");
    }

    private boolean refusee(RequestMethod methode, String patron) throws Exception {
        String chemin = patron.replaceAll("\\{[^/]+}", UUID.randomUUID().toString()).replace("/**", "");
        return INACTIF.equals(code(mvc.perform(intervenant(request(HttpMethod.valueOf(methode.name()),
                java.net.URI.create(chemin)))).andReturn().getResponse()));
    }

    @Test
    @DisplayName("chaque chaîne de sécurité qui établit une identité porte le filtre, après elle et son quota")
    void toutesLesChaines() {
        List<List<Class<? extends Filter>>> filtres = chaines.stream().map(chaine -> chaine.getFilters().stream()
                .<Class<? extends Filter>>map(Filter::getClass).toList()).toList();

        // Les autres chaînes (supervision, récepteur d'alertes) ne connaissent qu'un jeton de machine, sans établissement.
        assertThat(filtres).filteredOn(chaine -> chaine.contains(FiltreIdentite.class)
                        || chaine.contains(BearerTokenAuthenticationFilter.class))
                .hasSize(2).allSatisfy(chaine -> assertThat(chaine)
                        .containsSubsequence(FiltreDeQuota.class, FiltreDuModuleVhp.class)
                        .containsAnyOf(FiltreIdentite.class, BearerTokenAuthenticationFilter.class));
    }

    @Test
    @DisplayName("le manifeste se publie de lui-même après le démarrage")
    void manifestePublie() {
        await().untilAsserted(() -> assertThat(PLATEFORME.manifeste()).isNotNull());
        assertThat(PLATEFORME.manifeste().path("code").asString()).isEqualTo("SAD");
    }
}
