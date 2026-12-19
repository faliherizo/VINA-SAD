package ca.vinaitsolution.telesoin.federation;

import static org.assertj.core.api.Assertions.assertThat;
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
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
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
 * Le fournisseur d'identités de DÉMONSTRATION d'OVH, tel que versionné (US-631, ADR-0235) : le royaume
 * {@code deploiement/ovh/keycloak/royaumes/telesoin-sq-cn.json} importé dans un <strong>Keycloak réel</strong>, de la
 * version qui tourne sur OVH (celui de VinaSign), avec le thème VINA, face à un <strong>PostgreSQL réel</strong>.
 *
 * <p>Ce qui est éprouvé ici est ce qu'aucun essai à doublure ne peut dire : que le royaume <em>versionné</em> exige
 * bien le second facteur (inscription TOTP à la première connexion, code à chaque connexion), que son jeton porte
 * {@code amr} = {@code pwd}, {@code otp}, {@code mfa}, qu'il refuse l'autorisation sans PKCE S256 et le flux implicite,
 * et que Télésoin — {@code mfaExigeeDuFournisseur} levé — refuse un jeton du même fournisseur qui n'atteste pas le
 * multifacteur (devis 18.1, 18.2, 18.4, 18.12, 18.14).
 *
 * <p>Deux écarts au fichier versionné, et deux seulement, tous deux propres au banc : {@code sslRequired} passe de
 * {@code all} à {@code external} (le banc parle HTTP sur la boucle locale), et l'essai ajoute ses comptes, le secret
 * du client et un client témoin « sans multifacteur » que le royaume de démonstration n'a pas.
 */
@AutoConfigureMockMvc
@Import(FournisseurDeDemonstrationOvhTest.Doublures.class)
@DisplayName("Fournisseur de démonstration d'OVH : royaume versionné, MFA exigée, amr « mfa », PKCE (US-631)")
class FournisseurDeDemonstrationOvhTest extends SurPostgresReel {

    /** La version de vinasign-keycloak sur OVH : c'est elle qui doit accepter le royaume versionné. */
    static final String IMAGE = "quay.io/keycloak/keycloak:26.3";
    static final String ROYAUME = "telesoin-sq-cn";
    static final String RETOUR = "https://telesoin.vinaitsolution.com/api/session/federation/retour";
    private static final Path DOSSIER = Path.of("..", "..", "deploiement", "ovh", "keycloak").toAbsolutePath().normalize();
    private static final String MOT_DE_PASSE = "Banc-d-essai-US631-mot-de-passe";
    private static final String SECRET = "banc-d-essai-us631-secret-du-client-non-confidentiel";
    private static final String SECRET_SANS_MFA = "banc-d-essai-us631-secret-sans-mfa-non-confidentiel";
    /** Graine brute, telle que Keycloak la garde; l'application du téléphone en reçoit l'encodage base32. */
    private static final String GRAINE = "BancUS631GraineTotpA";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    /** Une balise de formulaire de Keycloak, quel que soit l'ordre de ses attributs. */
    private static final Pattern FORMULAIRE = Pattern.compile("<form\\b[^>]*\\bid=\"kc-[^>]*>");
    private static final Pattern IDENTIFIANT = Pattern.compile("\\bid=\"(kc-[a-z-]+)\"");
    private static final Pattern ACTION = Pattern.compile("\\baction=\"([^\"]+)\"");
    private static final Pattern GRAINE_PROPOSEE = Pattern.compile("name=\"totpSecret\" value=\"([^\"]+)\"");
    private static GenericContainer<?> keycloak;

    @TestConfiguration
    static class Doublures {

        @Bean
        @Primary
        CoffreDeSecrets coffreDuBanc() {
            return reference -> switch (reference.nomDeVariable()) {
                case "TELESOIN_OIDC_DEMO_SQ_CN" -> Optional.of(SECRET);
                case "TELESOIN_OIDC_BANC_SANS_MFA" -> Optional.of(SECRET_SANS_MFA);
                default -> Optional.empty();
            };
        }
    }

    static JsonNode royaumeVersionne() throws Exception {
        return JSON.readTree(DOSSIER.resolve("royaumes").resolve(ROYAUME + ".json").toFile());
    }

    @SuppressWarnings("resource") // conteneur de la JVM, arrêté par Testcontainers (Ryuk) à la sortie
    static synchronized GenericContainer<?> keycloak() throws Exception {
        if (keycloak == null) {
            Path banc = Files.createTempDirectory("royaume-us631");
            Files.writeString(banc.resolve(ROYAUME + ".json"), JSON.writeValueAsString(royaumeDuBanc()));
            keycloak = new GenericContainer<>(IMAGE)
                    .withCopyFileToContainer(MountableFile.forHostPath(banc.resolve(ROYAUME + ".json")),
                            "/opt/keycloak/data/import/" + ROYAUME + ".json")
                    .withCopyFileToContainer(MountableFile.forHostPath(DOSSIER.resolve("theme").resolve("vina-telesoin")),
                            "/opt/keycloak/themes/vina-telesoin")
                    .withEnv("KC_BOOTSTRAP_ADMIN_USERNAME", "admin")
                    .withEnv("KC_BOOTSTRAP_ADMIN_PASSWORD", "admin-du-banc")
                    .withCommand("start-dev", "--import-realm")
                    .withExposedPorts(8080)
                    .waitingFor(Wait.forHttp("/realms/" + ROYAUME + "/.well-known/openid-configuration")
                            .forPort(8080).withStartupTimeout(Duration.ofMinutes(8)));
            keycloak.start();
        }
        return keycloak;
    }

    /** Le royaume versionné, plus ce que le banc ajoute : comptes, secrets, client témoin sans multifacteur. */
    static ObjectNode royaumeDuBanc() throws Exception {
        ObjectNode royaume = (ObjectNode) royaumeVersionne();
        royaume.put("sslRequired", "external");
        ObjectNode client = (ObjectNode) royaume.withArray("clients").get(0);
        client.put("secret", SECRET);

        // Parcours « mot de passe seul », lié au seul client témoin : ses jetons n'attestent pas le multifacteur.
        String parcours = "0d0b5e11-us63-4000-8000-0000000000f1".replace("us63", "0631");
        royaume.withArray("authenticationFlows").addObject().put("id", parcours).put("alias", "banc-mot-de-passe-seul")
                .put("providerId", "basic-flow").put("topLevel", true).put("builtIn", false)
                .putArray("authenticationExecutions").addObject().put("authenticator", "auth-username-password-form")
                .put("authenticatorConfig", "amr-pwd").put("authenticatorFlow", false).put("requirement", "REQUIRED")
                .put("priority", 10).put("userSetupAllowed", false);
        ObjectNode temoin = client.deepCopy();
        temoin.put("clientId", "telesoin-sans-mfa").put("secret", SECRET_SANS_MFA);
        temoin.putObject("authenticationFlowBindingOverrides").put("browser", parcours);
        royaume.withArray("clients").add(temoin);

        ArrayNode comptes = royaume.putArray("users");
        compte(comptes, "7e1e5011-0c00-4000-8000-0000000b0101", "banc.preinscrite", true);
        compte(comptes, "7e1e5011-0c00-4000-8000-0000000b0102", "banc.a.inscrire", false);
        compte(comptes, "7e1e5011-0c00-4000-8000-0000000b0103", "banc.sans.mfa.exigee", true);
        compte(comptes, "7e1e5011-0c00-4000-8000-0000000b0104", "banc.sans.mfa.toleree", true);
        // Un code TOTP ne sert qu'une fois par compte : le jeton lu directement vient d'un compte qui lui est propre.
        compte(comptes, "7e1e5011-0c00-4000-8000-0000000b0105", "banc.jeton", true);
        compte(comptes, "7e1e5011-0c00-4000-8000-0000000b0106", "banc.desactivee", true);
        return royaume;
    }

    /** Même forme que les comptes créés sur OVH par importer-sur-l-hote.sh (« totp-preinscrit » ou « a-inscrire »). */
    private static void compte(ArrayNode comptes, String id, String identifiant, boolean preinscrit) {
        ObjectNode compte = comptes.addObject().put("id", id).put("username", identifiant).put("firstName", "Banc")
                .put("lastName", identifiant).put("enabled", true);
        ArrayNode lettres = compte.putArray("credentials");
        lettres.addObject().put("type", "password").put("value", MOT_DE_PASSE).put("temporary", false);
        ArrayNode actions = compte.putArray("requiredActions");
        if (preinscrit) {
            lettres.addObject().put("type", "otp").put("userLabel", "banc")
                    .put("secretData", "{\"value\":\"" + GRAINE + "\"}")
                    .put("credentialData", "{\"subType\":\"totp\",\"digits\":6,\"counter\":0,\"period\":30,"
                            + "\"algorithm\":\"HmacSHA1\"}");
        } else {
            actions.add("CONFIGURE_TOTP");
        }
    }

    static String emetteur() throws Exception {
        return "http://localhost:" + keycloak().getMappedPort(8080) + "/realms/" + ROYAUME;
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

    private static IdentifiantEtablissement demonstration;
    private static IdentifiantEtablissement exigeante;
    private static IdentifiantEtablissement tolerante;
    private static int adresses;

    @BeforeEach
    void preparer() throws Exception {
        if (demonstration != null) {
            return;
        }
        demonstration = nouvelEtablissement();
        exigeante = nouvelEtablissement();
        tolerante = nouvelEtablissement();
        compte("banc.preinscrite", demonstration);
        compte("banc.a.inscrire", demonstration);
        compte("banc.sans.mfa.exigee", exigeante);
        compte("banc.sans.mfa.toleree", tolerante);
        compte("banc.desactivee", demonstration);
        // Comme deposer-les-royaumes.sh declarer-les-fournisseurs sur OVH : MFA exigée du fournisseur.
        configurer(demonstration, "telesoin", "TELESOIN_OIDC_DEMO_SQ_CN", true);
        configurer(exigeante, "telesoin-sans-mfa", "TELESOIN_OIDC_BANC_SANS_MFA", true);
        configurer(tolerante, "telesoin-sans-mfa", "TELESOIN_OIDC_BANC_SANS_MFA", false);
    }

    private void compte(String identifiant, IdentifiantEtablissement de) {
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, de,
                "Compte " + identifiant, Set.of(Role.ROLE_TS_INTERVENANT), empreintes.calculer("MotDePasseAssezLong!"),
                false), Instant.now()));
    }

    private void configurer(IdentifiantEtablissement etablissement, String client, String variable, boolean mfa)
            throws Exception {
        String corps = """
                {"libelle":"Keycloak de démonstration %s","emetteur":"%s","identifiantClient":"%s",
                 "referenceDuSecret":"env:%s","revendicationDIdentifiant":"preferred_username",
                 "portees":[],"mfaExigeeDuFournisseur":%s,"active":true}"""
                .formatted(etablissement.code(), emetteur(), client, variable, mfa);
        int statut = mvc.perform(depuis(put("/api/exploitation/etablissements/{code}/federation", etablissement.code()))
                .header("X-Telesoin-Utilisateur", "exploitant.essai")
                .header("X-Telesoin-Etablissement", etablissement.code())
                .header("X-Telesoin-Roles", "ROLE_TS_SUPER_ADMIN")
                .contentType(MediaType.APPLICATION_JSON).content(corps)).andReturn().getResponse().getStatus();
        assertThat(statut).isEqualTo(200);
    }

    private static synchronized MockHttpServletRequestBuilder depuis(MockHttpServletRequestBuilder requete) {
        int rang = ++adresses;
        return requete.with(demande -> {
            demande.setRemoteAddr("10.163.%d.%d".formatted(rang / 256 % 256, rang % 256));
            return demande;
        });
    }

    // ------------------------------------------------------------------------------------------------------------
    // Le navigateur chez Keycloak : formulaires remplis comme une personne le ferait, retour rendu sans être suivi.
    // ------------------------------------------------------------------------------------------------------------

    /** Ce qu'un navigateur a vu chez le fournisseur : les écrans traversés, puis l'adresse de retour. */
    record Parcours(List<String> ecrans, URI retour) {
    }

    private static final class Navigateur {

        private final HttpClient client = HttpClient.newBuilder()
                .cookieHandler(new FederationEntraSurKeycloakTest.TemoinsDUnNavigateurLocal())
                .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(10)).build();

        HttpResponse<String> obtenir(URI adresse) throws Exception {
            return client.send(HttpRequest.newBuilder(adresse).GET().build(), HttpResponse.BodyHandlers.ofString());
        }

        HttpResponse<String> soumettre(String action, Map<String, String> champs) throws Exception {
            StringBuilder corps = new StringBuilder();
            champs.forEach((nom, valeur) -> corps.append(corps.isEmpty() ? "" : "&").append(nom).append('=')
                    .append(URLEncoder.encode(valeur, StandardCharsets.UTF_8)));
            return client.send(HttpRequest.newBuilder(URI.create(action.replace("&amp;", "&")))
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(corps.toString())).build(),
                    HttpResponse.BodyHandlers.ofString());
        }
    }

    /**
     * Connexion complète : identifiant et mot de passe, puis le second facteur que Keycloak demande — code TOTP de la
     * graine, ou inscription d'une application (la graine proposée par la page) suivie de son premier code.
     */
    static Parcours chezKeycloak(URI autorisation, String utilisateur) throws Exception {
        Navigateur navigateur = new Navigateur();
        List<String> ecrans = new ArrayList<>();
        HttpResponse<String> reponse = navigateur.obtenir(autorisation);
        for (int etape = 0; etape < 6; etape++) {
            if (reponse.statusCode() == 302) {
                URI suite = URI.create(reponse.headers().firstValue("Location").orElseThrow());
                if (suite.toString().startsWith(RETOUR)) {
                    return new Parcours(ecrans, suite);
                }
                reponse = navigateur.obtenir(suite);
                continue;
            }
            assertThat(reponse.statusCode()).as(reponse.body()).isEqualTo(200);
            Matcher formulaire = FORMULAIRE.matcher(reponse.body());
            assertThat(formulaire.find()).as("un formulaire de Keycloak : " + reponse.body()).isTrue();
            Matcher identifiant = IDENTIFIANT.matcher(formulaire.group());
            Matcher action = ACTION.matcher(formulaire.group());
            assertThat(identifiant.find() && action.find()).as(formulaire.group()).isTrue();
            String ecran = identifiant.group(1);
            String adresse = action.group(1);
            ecrans.add(ecran);
            assertThat(reponse.body()).as("thème VINA du royaume").contains("VINA TÉLÉSOIN");
            reponse = switch (ecran) {
                case "kc-form-login" -> navigateur.soumettre(adresse,
                        Map.of("username", utilisateur, "password", MOT_DE_PASSE, "credentialId", ""));
                case "kc-otp-login-form" -> navigateur.soumettre(adresse,
                        Map.of("otp", codeTotp(GRAINE), "login", "Se connecter"));
                case "kc-totp-settings-form" -> {
                    Matcher graine = GRAINE_PROPOSEE.matcher(reponse.body());
                    assertThat(graine.find()).isTrue();
                    yield navigateur.soumettre(adresse, Map.of("totp", codeTotp(graine.group(1)),
                            "totpSecret", graine.group(1), "mode", "manual", "userLabel", "banc"));
                }
                default -> throw new AssertionError("écran inattendu : " + ecran);
            };
        }
        throw new AssertionError("le fournisseur n'a pas rendu la main : " + ecrans);
    }

    /** RFC 6238 : HMAC-SHA1 de la graine brute, pas de 30 s, 6 chiffres. */
    static String codeTotp(String graine) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec(graine.getBytes(StandardCharsets.US_ASCII), "HmacSHA1"));
        byte[] empreinte = mac.doFinal(ByteBuffer.allocate(8).putLong(Instant.now().getEpochSecond() / 30).array());
        int decalage = empreinte[empreinte.length - 1] & 0xf;
        int nombre = ((empreinte[decalage] & 0x7f) << 24) | ((empreinte[decalage + 1] & 0xff) << 16)
                | ((empreinte[decalage + 2] & 0xff) << 8) | (empreinte[decalage + 3] & 0xff);
        return "%06d".formatted(nombre % 1_000_000);
    }

    private Parcours seConnecter(IdentifiantEtablissement etablissement, String utilisateur, StringBuilder destination)
            throws Exception {
        MvcResult depart = mvc.perform(depuis(get("/api/session/federation/depart")
                .param("etablissement", etablissement.code()))).andReturn();
        assertThat(depart.getResponse().getStatus()).isEqualTo(200);
        URI adresse = URI.create(JSON.readTree(depart.getResponse().getContentAsString()).get("adresse").asString());
        MockHttpSession session = (MockHttpSession) depart.getRequest().getSession(false);
        Parcours parcours = chezKeycloak(adresse, utilisateur);
        MvcResult fin = mvc.perform(depuis(get("/api/session/federation/retour?" + parcours.retour().getRawQuery()))
                .session(session)).andReturn();
        destination.append(fin.getResponse().getRedirectedUrl());
        return parcours;
    }

    /** Un jeton d'identité obtenu directement du royaume, flux et PKCE compris, pour en lire les revendications. */
    private static JsonNode revendications(String client, String secret, String utilisateur) throws Exception {
        String verificateur = "v".repeat(43) + "-banc-us631";
        String defi = Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256")
                .digest(verificateur.getBytes(StandardCharsets.US_ASCII)));
        URI autorisation = URI.create(emetteur() + "/protocol/openid-connect/auth?response_type=code&client_id="
                + client + "&scope=openid&state=" + "s".repeat(40) + "&nonce=" + "n".repeat(40) + "&code_challenge="
                + defi + "&code_challenge_method=S256&redirect_uri=" + URLEncoder.encode(RETOUR, StandardCharsets.UTF_8));
        String code = FederationEntraSurKeycloakTest.parametres(chezKeycloak(autorisation, utilisateur).retour())
                .get("code");
        String formulaire = "grant_type=authorization_code&client_id=" + client + "&client_secret=" + secret
                + "&code=" + URLEncoder.encode(code, StandardCharsets.UTF_8) + "&code_verifier=" + verificateur
                + "&redirect_uri=" + URLEncoder.encode(RETOUR, StandardCharsets.UTF_8);
        HttpResponse<String> reponse = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                        URI.create(emetteur() + "/protocol/openid-connect/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulaire)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(reponse.statusCode()).as(reponse.body()).isEqualTo(200);
        String jeton = JSON.readTree(reponse.body()).get("id_token").asString();
        return JSON.readTree(Base64.getUrlDecoder().decode(jeton.split("\\.")[1]));
    }

    // ------------------------------------------------------------------------------------------------------------

    @Test
    @DisplayName("le royaume versionné : client confidentiel, PKCE S256, retour exact, openid seul, sécurité du royaume")
    void royaumeVersionneConforme() throws Exception {
        JsonNode royaume = royaumeVersionne();
        assertThat(royaume.path("sslRequired").asString()).isEqualTo("all");
        assertThat(royaume.path("loginTheme").asString()).isEqualTo("vina-telesoin");
        assertThat(royaume.path("defaultLocale").asString()).isEqualTo("fr");
        assertThat(royaume.path("supportedLocales").toString()).isEqualTo("[\"fr\",\"en\"]");
        // 18.14 : force brute et politique de mots de passe.
        assertThat(royaume.path("bruteForceProtected").asBoolean()).isTrue();
        assertThat(royaume.path("failureFactor").asInt()).isBetween(1, 5);
        assertThat(royaume.path("passwordPolicy").asString()).contains("length(12)", "notUsername", "passwordHistory(");
        assertThat(royaume.path("ssoSessionIdleTimeout").asInt()).isLessThanOrEqualTo(1800);
        assertThat(royaume.path("ssoSessionMaxLifespan").asInt()).isLessThanOrEqualTo(36000);
        // 18.13 : événements de connexion et d'administration, conservés 90 jours.
        assertThat(royaume.path("eventsEnabled").asBoolean()).isTrue();
        assertThat(royaume.path("adminEventsEnabled").asBoolean()).isTrue();
        assertThat(royaume.path("eventsExpiration").asLong()).isEqualTo(7_776_000L);
        assertThat(royaume.path("attributes").path("adminEventsExpiration").asString()).isEqualTo("7776000");
        // 18.4 : TOTP inscrit par tous, parcours de connexion au second facteur obligatoire.
        assertThat(royaume.path("browserFlow").asString()).isEqualTo("navigateur-telesoin");
        assertThat(royaume.path("requiredActions").findValuesAsString("alias")).contains("CONFIGURE_TOTP",
                "webauthn-register");
        royaume.path("requiredActions").forEach(action -> {
            if ("CONFIGURE_TOTP".equals(action.path("alias").asString())) {
                assertThat(action.path("defaultAction").asBoolean()).isTrue();
            }
        });

        JsonNode client = royaume.path("clients").get(0);
        assertThat(client.path("clientId").asString()).isEqualTo("telesoin");
        assertThat(client.has("secret")).as("aucun secret versionné").isFalse();
        assertThat(client.path("publicClient").asBoolean()).isFalse();
        assertThat(client.path("standardFlowEnabled").asBoolean()).isTrue();
        assertThat(client.path("implicitFlowEnabled").asBoolean()).isFalse();
        assertThat(client.path("directAccessGrantsEnabled").asBoolean()).isFalse();
        assertThat(client.path("serviceAccountsEnabled").asBoolean()).isFalse();
        assertThat(client.path("frontchannelLogout").asBoolean()).isFalse();
        assertThat(client.path("redirectUris").toString()).isEqualTo("[\"" + RETOUR + "\"]");
        assertThat(client.path("attributes").path("pkce.code.challenge.method").asString()).isEqualTo("S256");
        // 18.2 : aucune portée « profile », « email » ni « roles » par défaut.
        assertThat(client.path("defaultClientScopes").toString()).isEqualTo("[\"basic\",\"acr\"]");
        assertThat(client.path("optionalClientScopes").size()).isZero();
        assertThat(client.path("protocolMappers").findValuesAsString("protocolMapper")).contains("oidc-amr-mapper");
    }

    @Test
    @DisplayName("compte préinscrit : mot de passe puis code TOTP; Télésoin, MFA exigée, ouvre la session")
    void codeExigeAChaqueConnexion() throws Exception {
        StringBuilder destination = new StringBuilder();
        Parcours parcours = seConnecter(demonstration, "banc.preinscrite", destination);
        assertThat(parcours.ecrans()).containsExactly("kc-form-login", "kc-otp-login-form");
        assertThat(destination.toString()).isEqualTo("/connexion?federation=ok");
    }

    @Test
    @DisplayName("première connexion sans second facteur : inscription TOTP imposée avant le retour à Télésoin")
    void inscriptionImposeeALaPremiereConnexion() throws Exception {
        StringBuilder destination = new StringBuilder();
        Parcours parcours = seConnecter(demonstration, "banc.a.inscrire", destination);
        assertThat(parcours.ecrans()).containsExactly("kc-form-login", "kc-totp-settings-form");
        assertThat(destination.toString()).isEqualTo("/connexion?federation=ok");
    }

    @Test
    @DisplayName("le jeton porte amr = pwd, otp, mfa — et rien d'autre que l'identifiant de rattachement (18.2)")
    void revendicationAmr() throws Exception {
        JsonNode jeton = revendications("telesoin", SECRET, "banc.jeton");
        assertThat(jeton.path("amr").toString()).isEqualTo("[\"pwd\",\"otp\",\"mfa\"]");
        assertThat(jeton.path("preferred_username").asString()).isEqualTo("banc.jeton");
        assertThat(jeton.path("sub").asString()).isEqualTo("7e1e5011-0c00-4000-8000-0000000b0105");
        assertThat(jeton.has("email")).isFalse();
        assertThat(jeton.has("name")).isFalse();
        assertThat(jeton.has("given_name")).isFalse();
        assertThat(jeton.has("realm_access")).isFalse();
    }

    @Test
    @DisplayName("autorisation sans PKCE S256, ou en flux implicite : refusée par le royaume")
    void pkceEtFluxImplicite() throws Exception {
        String base = emetteur() + "/protocol/openid-connect/auth?client_id=telesoin&scope=openid&state="
                + "s".repeat(40) + "&nonce=" + "n".repeat(40) + "&redirect_uri="
                + URLEncoder.encode(RETOUR, StandardCharsets.UTF_8);
        HttpResponse<String> sansPkce = new Navigateur().obtenir(URI.create(base + "&response_type=code"));
        assertThat(sansPkce.statusCode()).isEqualTo(302);
        assertThat(URLDecoderUtf8.decoder(sansPkce.headers().firstValue("Location").orElseThrow()))
                .startsWith(RETOUR).contains("error=invalid_request").contains("code_challenge_method");

        HttpResponse<String> plain = new Navigateur().obtenir(URI.create(base
                + "&response_type=code&code_challenge=" + "c".repeat(43) + "&code_challenge_method=plain"));
        assertThat(URLDecoderUtf8.decoder(plain.headers().firstValue("Location").orElseThrow()))
                .contains("error=invalid_request");

        HttpResponse<String> implicite = new Navigateur().obtenir(URI.create(base + "&response_type=id_token"));
        assertThat(URLDecoderUtf8.decoder(implicite.headers().firstValue("Location").orElse(implicite.body())))
                .contains("unauthorized_client");
    }

    @Test
    @DisplayName("même fournisseur, jeton sans « mfa » : refusé si la MFA est exigée, admis sinon (18.4)")
    void jetonSansMfaRefuse() throws Exception {
        assertThat(revendications("telesoin-sans-mfa", SECRET_SANS_MFA, "banc.sans.mfa.toleree").path("amr")
                .toString()).isEqualTo("[\"pwd\"]");

        StringBuilder refusee = new StringBuilder();
        Parcours parcours = seConnecter(exigeante, "banc.sans.mfa.exigee", refusee);
        assertThat(parcours.ecrans()).containsExactly("kc-form-login");
        assertThat(refusee.toString()).isEqualTo("/connexion?federation=refus");
        assertThat(comptes.parIdentifiantDeConnexion("banc.sans.mfa.exigee")).isPresent();

        StringBuilder admise = new StringBuilder();
        seConnecter(tolerante, "banc.sans.mfa.toleree", admise);
        assertThat(admise.toString()).as("c'est bien l'exigence de MFA, et elle seule, qui refuse")
                .isEqualTo("/connexion?federation=ok");
    }

    @Test
    @DisplayName("désactivée dans le royaume, la personne ne s'authentifie plus : l'accès à Télésoin est fermé (18.7)")
    void desactivationFermeLAcces() throws Exception {
        StringBuilder avant = new StringBuilder();
        seConnecter(demonstration, "banc.desactivee", avant);
        assertThat(avant.toString()).isEqualTo("/connexion?federation=ok");

        String base = "http://localhost:" + keycloak().getMappedPort(8080);
        HttpResponse<String> jeton = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                        URI.create(base + "/realms/master/protocol/openid-connect/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "grant_type=password&client_id=admin-cli&username=admin&password=admin-du-banc")).build(),
                HttpResponse.BodyHandlers.ofString());
        String administrateur = JSON.readTree(jeton.body()).get("access_token").asString();
        HttpResponse<String> desactivee = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(base
                        + "/admin/realms/" + ROYAUME + "/users/7e1e5011-0c00-4000-8000-0000000b0106"))
                .header("Authorization", "Bearer " + administrateur).header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString("{\"enabled\":false}")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(desactivee.statusCode()).isEqualTo(204);

        MvcResult depart = mvc.perform(depuis(get("/api/session/federation/depart")
                .param("etablissement", demonstration.code()))).andReturn();
        URI adresse = URI.create(JSON.readTree(depart.getResponse().getContentAsString()).get("adresse").asString());
        Navigateur navigateur = new Navigateur();
        Matcher formulaire = FORMULAIRE.matcher(navigateur.obtenir(adresse).body());
        assertThat(formulaire.find()).isTrue();
        Matcher action = ACTION.matcher(formulaire.group());
        assertThat(action.find()).isTrue();
        HttpResponse<String> refusee = navigateur.soumettre(action.group(1),
                Map.of("username", "banc.desactivee", "password", MOT_DE_PASSE, "credentialId", ""));
        assertThat(refusee.statusCode()).as("aucun retour vers Télésoin : le fournisseur refuse").isNotEqualTo(302);
        assertThat(refusee.body()).doesNotContain("kc-otp-login-form");
    }

    /** Lecture d'une adresse de retour encodée. */
    private static final class URLDecoderUtf8 {

        static String decoder(String adresse) {
            return java.net.URLDecoder.decode(adresse, StandardCharsets.UTF_8);
        }
    }
}
