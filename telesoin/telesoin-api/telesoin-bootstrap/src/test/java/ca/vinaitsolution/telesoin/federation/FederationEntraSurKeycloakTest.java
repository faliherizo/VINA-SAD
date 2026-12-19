package ca.vinaitsolution.telesoin.federation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.MountableFile;

/**
 * Connexion institutionnelle de bout en bout contre un <strong>Keycloak réel</strong> qui émet des jetons à la forme
 * d'Entra ID v2.0, et un <strong>PostgreSQL réel</strong> (devis 18.1, 18.2, 18.12; ADR-0025, ADR-0158).
 *
 * <p>Deux royaumes du bac à sable ({@code bac-a-sable/keycloak-entra}) tiennent lieu de deux locataires Entra, un par
 * établissement. Le navigateur est remplacé par un client HTTP qui remplit le vrai formulaire de connexion de Keycloak;
 * tout le reste — découverte, clefs publiées, PKCE, état, nonce, signature RS256 — est celui de la production.
 *
 * <p><strong>Ce n'est pas Entra ID</strong> : l'essai réel, facultatif, est {@code ConnexionEntraReelle} côté
 * interface (variables {@code TELESOIN_ESSAI_ENTRA_*}).
 */
@AutoConfigureMockMvc
@Import(FederationEntraSurKeycloakTest.Doublures.class)
@DisplayName("Fédération OIDC « à la forme d'Entra ID » contre Keycloak et PostgreSQL réels (ADR-0158)")
class FederationEntraSurKeycloakTest extends SurPostgresReel {

    static final String IMAGE = "quay.io/keycloak/keycloak:26.8.2";
    static final String RETOUR = "https://telesoin.essai/api/session/federation/retour";
    static final String MOT_DE_PASSE = "Bac-a-sable-2026!";
    private static final String SECRET_CN = "bac-a-sable-secret-entra-sq-cn-non-confidentiel";
    private static final String SECRET_AT = "bac-a-sable-secret-entra-sq-at-non-confidentiel";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Pattern FORMULAIRE = Pattern.compile("<form[^>]*id=\"kc-form-login\"[^>]*action=\"([^\"]+)\"");
    private static GenericContainer<?> keycloak;

    @TestConfiguration
    static class Doublures {

        /** Les secrets des deux clients, tels que l'orchestrateur les fournirait par l'environnement. */
        @Bean
        @Primary
        CoffreDeSecrets coffreDuBacASable() {
            return reference -> switch (reference.nomDeVariable()) {
                case "OIDC_ENTRA_CN" -> Optional.of(SECRET_CN);
                case "OIDC_ENTRA_AT" -> Optional.of(SECRET_AT);
                default -> Optional.empty();
            };
        }
    }

    @SuppressWarnings("resource") // conteneur de la JVM, arrêté par Testcontainers (Ryuk) à la sortie
    static synchronized GenericContainer<?> keycloak() {
        if (keycloak == null) {
            Path dossier = Path.of("..", "..", "bac-a-sable", "keycloak-entra").toAbsolutePath().normalize();
            keycloak = new GenericContainer<>(IMAGE)
                    .withCopyFileToContainer(MountableFile.forHostPath(dossier.resolve("entra-simule-sq-cn-realm.json")),
                            "/opt/keycloak/data/import/entra-simule-sq-cn-realm.json")
                    .withCopyFileToContainer(MountableFile.forHostPath(dossier.resolve("entra-simule-sq-at-realm.json")),
                            "/opt/keycloak/data/import/entra-simule-sq-at-realm.json")
                    .withCommand("start-dev", "--import-realm")
                    .withExposedPorts(8080)
                    .waitingFor(Wait.forHttp("/realms/entra-simule-sq-at/.well-known/openid-configuration")
                            .forPort(8080).withStartupTimeout(Duration.ofMinutes(8)));
            keycloak.start();
        }
        return keycloak;
    }

    static String emetteur(String royaume) {
        return "http://localhost:" + keycloak().getMappedPort(8080) + "/realms/" + royaume;
    }

    @DynamicPropertySource
    static void federation(DynamicPropertyRegistry registre) {
        registre.add("telesoin.federation.retour", () -> RETOUR);
        registre.add("telesoin.federation.retour-application", () -> "/connexion");
        // Keycloak écoute sur la boucle locale : la garde des adresses sortantes (ADR-0145) l'interdirait sinon.
        registre.add("telesoin.federation.reseaux-internes-permis", () -> "true");
    }

    @Autowired private MockMvc mvc;
    @Autowired private DepotComptes comptes;
    @Autowired private EmpreinteMotDePasse empreintes;
    @Autowired private JdbcTemplate jdbc;

    private static IdentifiantEtablissement capitale;
    private static IdentifiantEtablissement abitibi;
    private static int adresses;

    @BeforeEach
    void preparer() throws Exception {
        if (capitale != null) {
            return;
        }
        capitale = nouvelEtablissement();
        abitibi = nouvelEtablissement();
        compte("essai.cn.intervenante", capitale, Role.ROLE_TS_INTERVENANT);
        compte("essai.cn.renommee", capitale, Role.ROLE_TS_INTERVENANT);
        compte("essai.at.intervenant", abitibi, Role.ROLE_TS_INTERVENANT);
        configurer(capitale, "entra-simule-sq-cn", "OIDC_ENTRA_CN");
        configurer(abitibi, "entra-simule-sq-at", "OIDC_ENTRA_AT");
    }

    private void compte(String identifiant, IdentifiantEtablissement de, Role role) {
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, de,
                "Compte " + identifiant, Set.of(role), empreintes.calculer("MotDePasseAssezLong!"), false),
                Instant.now()));
    }

    private void configurer(IdentifiantEtablissement etablissement, String royaume, String variable) throws Exception {
        String corps = """
                {"libelle":"Entra ID simulé %s","emetteur":"%s","identifiantClient":"telesoin",
                 "referenceDuSecret":"env:%s","revendicationDIdentifiant":"preferred_username",
                 "portees":[],"mfaExigeeDuFournisseur":false,"active":true}"""
                .formatted(etablissement.code(), emetteur(royaume), variable);
        int statut = mvc.perform(depuis(put("/api/exploitation/etablissements/{code}/federation", etablissement.code()))
                .header("X-Telesoin-Utilisateur", "exploitant.essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", "ROLE_TS_SUPER_ADMIN")
                .contentType(MediaType.APPLICATION_JSON).content(corps)).andReturn().getResponse().getStatus();
        assertThat(statut).isEqualTo(200);
    }

    /** Chaque aller-retour vient d'une adresse distincte : la limitation de débit est partagée par le contexte. */
    private static synchronized MockHttpServletRequestBuilder depuis(MockHttpServletRequestBuilder requete) {
        int rang = ++adresses;
        return requete.with(demande -> {
            demande.setRemoteAddr("10.158.%d.%d".formatted(rang / 256 % 256, rang % 256));
            return demande;
        });
    }

    /** Départ chez Télésoin : l'adresse d'autorisation et la session qui retient la demande. */
    record Depart(URI adresse, MockHttpSession session) {

        String parametre(String nom) {
            return parametres(adresse).get(nom);
        }
    }

    /** Retour du fournisseur vers Télésoin : où l'application est renvoyée, et la session. */
    record Retour(String destination, MockHttpSession session) {
    }

    private Depart partir(IdentifiantEtablissement etablissement) throws Exception {
        MvcResult depart = mvc.perform(depuis(get("/api/session/federation/depart")
                .param("etablissement", etablissement.code()))).andReturn();
        assertThat(depart.getResponse().getStatus()).isEqualTo(200);
        return new Depart(URI.create(JSON.readTree(depart.getResponse().getContentAsString()).get("adresse").asString()),
                (MockHttpSession) depart.getRequest().getSession(false));
    }

    private Retour revenir(String requete, MockHttpSession session) throws Exception {
        MvcResult fin = mvc.perform(depuis(get("/api/session/federation/retour?" + requete)).session(session))
                .andReturn();
        return new Retour(fin.getResponse().getRedirectedUrl(), (MockHttpSession) fin.getRequest().getSession(false));
    }

    private Retour seConnecter(IdentifiantEtablissement etablissement, String utilisateur) throws Exception {
        Depart depart = partir(etablissement);
        return revenir(chezKeycloak(depart.adresse(), utilisateur).getRawQuery(), depart.session());
    }

    /**
     * Ce que ferait le navigateur chez Keycloak : suivre l'adresse d'autorisation, remplir le formulaire, et rendre
     * l'adresse de retour (code et état) sans la suivre.
     */
    static URI chezKeycloak(URI autorisation, String utilisateur) throws Exception {
        HttpClient navigateur = HttpClient.newBuilder().cookieHandler(new TemoinsDUnNavigateurLocal())
                .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(10)).build();
        HttpResponse<String> page = navigateur.send(HttpRequest.newBuilder(autorisation).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(page.statusCode()).as(page.body()).isEqualTo(200);
        Matcher action = FORMULAIRE.matcher(page.body());
        assertThat(action.find()).as("formulaire de connexion de Keycloak").isTrue();
        String formulaire = "username=" + URLEncoder.encode(utilisateur, StandardCharsets.UTF_8) + "&password="
                + URLEncoder.encode(MOT_DE_PASSE, StandardCharsets.UTF_8) + "&credentialId=";
        HttpResponse<String> soumis = navigateur.send(HttpRequest.newBuilder(
                        URI.create(action.group(1).replace("&amp;", "&")))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulaire)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(soumis.statusCode()).as(soumis.body()).isEqualTo(302);
        URI retour = URI.create(soumis.headers().firstValue("Location").orElseThrow());
        assertThat(retour.toString()).startsWith(RETOUR);
        return retour;
    }

    /**
     * Les témoins comme les garde un navigateur sur {@code localhost}. Keycloak 26 pose les siens « Secure;
     * SameSite=None » même en http; un navigateur les renvoie à localhost, tenu pour sûr, alors que le gestionnaire
     * de Java les retient et Keycloak répond « cookie de redémarrage de la connexion non trouvé ». L'attribut est
     * donc retiré à la réception, pour ce serveur d'essai seulement.
     */
    static final class TemoinsDUnNavigateurLocal extends CookieManager {

        @Override
        public void put(URI adresse, Map<String, java.util.List<String>> entetes) throws java.io.IOException {
            Map<String, java.util.List<String>> sansSecure = new LinkedHashMap<>();
            entetes.forEach((nom, valeurs) -> sansSecure.put(nom, nom != null && nom.equalsIgnoreCase("Set-Cookie")
                    ? valeurs.stream().map(v -> v.replaceAll("(?i);\\s*Secure(?=;|$)", "")).toList()
                    : valeurs));
            super.put(adresse, sansSecure);
        }
    }

    static Map<String, String> parametres(URI adresse) {
        Map<String, String> valeurs = new LinkedHashMap<>();
        for (String paire : adresse.getRawQuery().split("&")) {
            int egal = paire.indexOf('=');
            valeurs.put(URLDecoder.decode(paire.substring(0, egal), StandardCharsets.UTF_8),
                    URLDecoder.decode(paire.substring(egal + 1), StandardCharsets.UTF_8));
        }
        return valeurs;
    }

    private JsonNode session(MockHttpSession session) throws Exception {
        var reponse = mvc.perform(get("/api/session").session(session)).andReturn().getResponse();
        assertThat(reponse.getStatus()).isEqualTo(200);
        return JSON.readTree(reponse.getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("le départ demande openid seul, le code d'autorisation, PKCE S256, un état et un nonce")
    void depart() throws Exception {
        Depart depart = partir(capitale);
        assertThat(depart.adresse().toString()).startsWith(emetteur("entra-simule-sq-cn")
                + "/protocol/openid-connect/auth?");
        assertThat(depart.parametre("response_type")).isEqualTo("code");
        assertThat(depart.parametre("scope")).isEqualTo("openid");
        assertThat(depart.parametre("code_challenge_method")).isEqualTo("S256");
        assertThat(depart.parametre("state")).hasSizeGreaterThanOrEqualTo(32);
        assertThat(depart.parametre("nonce")).hasSizeGreaterThanOrEqualTo(32).isNotEqualTo(depart.parametre("state"));
        assertThat(depart.parametre("redirect_uri")).isEqualTo(RETOUR);
    }

    @Test
    @DisplayName("le jeton de Keycloak a bien la forme d'Entra ID v2.0 : oid, tid, ver, preferred_username, roles")
    void formeDuJeton() throws Exception {
        String jeton = jetonDIdentite("entra-simule-sq-cn", SECRET_CN, "essai.cn.intervenante");
        JsonNode revendications = JSON.readTree(Base64.getUrlDecoder().decode(jeton.split("\\.")[1]));
        assertThat(revendications.get("iss").asString()).isEqualTo(emetteur("entra-simule-sq-cn"));
        assertThat(revendications.get("sub").asString()).isEqualTo("3f7a1c52-0c1b-4d8e-9a01-00000000c103");
        assertThat(revendications.get("oid").asString()).isEqualTo("c0c1a000-0000-4000-8000-000000000103");
        assertThat(revendications.get("tid").asString()).isEqualTo("5b1f0c2a-7e11-4c0e-9a00-00000000c0c1");
        assertThat(revendications.get("ver").asString()).isEqualTo("2.0");
        assertThat(revendications.get("preferred_username").asString()).isEqualTo("essai.cn.intervenante");
        assertThat(revendications.get("roles").toString()).contains("Telesoin.SuperAdmin");
        assertThat(revendications.has("nonce")).isTrue();
    }

    @Test
    @DisplayName("connexion : session ouverte dans le bon établissement, rôles du compte Télésoin — jamais ceux d'Entra")
    void connexionEtRoles() throws Exception {
        Retour retour = seConnecter(capitale, "essai.cn.intervenante");
        assertThat(retour.destination()).isEqualTo("/connexion?federation=ok");
        JsonNode vue = session(retour.session());
        assertThat(vue.get("identifiant").asString()).isEqualTo("essai.cn.intervenante");
        assertThat(vue.get("nomAffichage").asString()).as("le nom vient du compte, non du jeton")
                .isEqualTo("Compte essai.cn.intervenante");
        assertThat(vue.get("etablissement").asString()).isEqualTo(capitale.code());
        assertThat(vue.get("etablissementFederation").asString()).isEqualTo(capitale.code());
        // Le jeton porte « Telesoin.SuperAdmin » et « Telesoin.Administration » : rien n'en est retenu.
        assertThat(vue.get("roles").toString()).isEqualTo("[\"ROLE_TS_INTERVENANT\"]");
        assertThat(vue.get("permissions").toString()).doesNotContain("plateforme.administrer");

        // Ce qui est conservé : l'émetteur, le sujet, le compte — ni jeton, ni courriel, ni rôle.
        Map<String, Object> liaison = jdbc.queryForMap("select emetteur, sujet, compte from liaison_institutionnelle "
                + "where etablissement = ? and retiree_le is null and compte = ?", capitale.code(),
                "essai.cn.intervenante");
        assertThat(liaison).containsEntry("emetteur", emetteur("entra-simule-sq-cn"))
                .containsEntry("sujet", "3f7a1c52-0c1b-4d8e-9a01-00000000c103");
        assertThat(jdbc.queryForObject("select count(*) from liaison_institutionnelle where sujet like '%@%' "
                + "or emetteur like '%eyJ%'", Integer.class)).isZero();

        // Déconnexion comme le navigateur la fait : témoin et en-tête anti-rejeu.
        var courante = mvc.perform(get("/api/session").session(retour.session())).andReturn().getResponse();
        MockHttpServletRequestBuilder fermer = delete("/api/session").session(retour.session());
        jakarta.servlet.http.Cookie temoin = courante.getCookie("XSRF-TOKEN");
        if (temoin != null) {
            fermer = fermer.cookie(temoin);
        }
        String jetonAntiRejeu = JSON.readTree(courante.getContentAsString()).path("jetonAntiRejeu").asString("");
        assertThat(mvc.perform(fermer.header("X-XSRF-TOKEN", jetonAntiRejeu)).andReturn().getResponse().getStatus())
                .isEqualTo(204);
        assertThat(mvc.perform(get("/api/session").session(retour.session())).andReturn().getResponse().getStatus())
                .as("déconnexion : la session Télésoin est fermée").isEqualTo(401);
    }

    @Test
    @DisplayName("deux établissements : chacun son locataire; le compte d'un locataire est refusé par l'autre")
    void deuxLocataires() throws Exception {
        assertThat(seConnecter(abitibi, "essai.at.intervenant").destination()).isEqualTo("/connexion?federation=ok");
        // Même UPN dans le locataire de l'Abitibi que le compte de la Capitale-Nationale : refusé.
        assertThat(seConnecter(abitibi, "essai.cn.intervenante").destination()).isEqualTo("/connexion?federation=refus");
        // Personne de l'annuaire sans compte Télésoin : aucun compte n'est créé à la volée.
        assertThat(seConnecter(capitale, "stagiaire.cn").destination()).isEqualTo("/connexion?federation=refus");
        assertThat(comptes.parIdentifiantDeConnexion("stagiaire.cn")).isEmpty();
    }

    @Test
    @DisplayName("état falsifié, retour rejoué, code d'une autre demande (autre nonce, autre PKCE) : refusés")
    void rejeux() throws Exception {
        Depart depart = partir(capitale);
        URI retour = chezKeycloak(depart.adresse(), "essai.cn.renommee");
        Map<String, String> recus = parametres(retour);
        String requete = retour.getRawQuery();

        // État falsifié : la demande est consommée et le retour refusé.
        String falsifie = "code=" + URLEncoder.encode(recus.get("code"), StandardCharsets.UTF_8) + "&state=autre";
        assertThat(revenir(falsifie, depart.session()).destination()).isEqualTo("/connexion?federation=refus");
        // Le vrai retour, rejoué après coup : la demande n'existe plus.
        assertThat(revenir(requete, depart.session()).destination()).isEqualTo("/connexion?federation=refus");

        // Un retour accepté, puis rejoué tel quel sur la même session : la demande a été consommée.
        Depart premiere = partir(capitale);
        URI premierRetour = chezKeycloak(premiere.adresse(), "essai.cn.renommee");
        Retour accepte = revenir(premierRetour.getRawQuery(), premiere.session());
        assertThat(accepte.destination()).isEqualTo("/connexion?federation=ok");
        assertThat(revenir(premierRetour.getRawQuery(), premiere.session()).destination())
                .isEqualTo("/connexion?federation=refus");

        // Le code d'une demande présenté avec l'état d'une autre : état juste, mais nonce et vérificateur PKCE sont
        // ceux de la seconde demande. Keycloak refuse l'échange (PKCE) avant même que le nonce soit lu; le refus
        // du nonce seul est éprouvé contre le fournisseur simulé (FederationOidcTest.nonceRejoue).
        Depart troisieme = partir(capitale);
        URI codeDeLaTroisieme = chezKeycloak(troisieme.adresse(), "essai.cn.renommee");
        Depart quatrieme = partir(capitale);
        String croise = "code=" + URLEncoder.encode(parametres(codeDeLaTroisieme).get("code"), StandardCharsets.UTF_8)
                + "&state=" + URLEncoder.encode(quatrieme.parametre("state"), StandardCharsets.UTF_8);
        assertThat(revenir(croise, quatrieme.session()).destination()).isEqualTo("/connexion?federation=refus");
    }

    @Test
    @DisplayName("autre émetteur : un code émis par le locataire de l’Abitibi n’ouvre rien à la Capitale-Nationale")
    void emetteurUsurpe() throws Exception {
        // Le départ vise la Capitale-Nationale; on présente le code émis par le locataire de l'Abitibi, pour le même
        // client et la même adresse de retour : l'échange se fait chez le fournisseur configuré, qui ne le connaît pas.
        Depart capitaleDepart = partir(capitale);
        Depart abitibiDepart = partir(abitibi);
        URI codeDAbitibi = chezKeycloak(abitibiDepart.adresse(), "essai.at.intervenant");
        String code = parametres(codeDAbitibi).get("code");
        String requete = "code=" + URLEncoder.encode(code, StandardCharsets.UTF_8) + "&state="
                + URLEncoder.encode(capitaleDepart.parametre("state"), StandardCharsets.UTF_8);
        assertThat(revenir(requete, capitaleDepart.session()).destination()).isEqualTo("/connexion?federation=refus");
        assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? "
                + "and acte = 'OUVRIR_SESSION' and reussi = false", Integer.class, capitale.code())).isPositive();
    }

    /** Un jeton d'identité obtenu directement (même flux, PKCE compris), pour en lire la forme. */
    private String jetonDIdentite(String royaume, String secret, String utilisateur) throws Exception {
        String verificateur = "v".repeat(43) + "-bac-a-sable";
        String defi = Base64.getUrlEncoder().withoutPadding().encodeToString(java.security.MessageDigest
                .getInstance("SHA-256").digest(verificateur.getBytes(StandardCharsets.US_ASCII)));
        String nonce = "n".repeat(40);
        URI autorisation = URI.create(emetteur(royaume) + "/protocol/openid-connect/auth?response_type=code"
                + "&client_id=telesoin&scope=openid&state=" + "s".repeat(40) + "&nonce=" + nonce
                + "&code_challenge=" + defi + "&code_challenge_method=S256&redirect_uri="
                + URLEncoder.encode(RETOUR, StandardCharsets.UTF_8));
        String code = parametres(chezKeycloak(autorisation, utilisateur)).get("code");
        String formulaire = "grant_type=authorization_code&client_id=telesoin&client_secret=" + secret + "&code="
                + URLEncoder.encode(code, StandardCharsets.UTF_8) + "&code_verifier=" + verificateur
                + "&redirect_uri=" + URLEncoder.encode(RETOUR, StandardCharsets.UTF_8);
        HttpResponse<String> reponse = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                        URI.create(emetteur(royaume) + "/protocol/openid-connect/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulaire)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(reponse.statusCode()).as(reponse.body()).isEqualTo(200);
        return JSON.readTree(reponse.body()).get("id_token").asString();
    }
}
