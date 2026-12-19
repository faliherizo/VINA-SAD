package ca.vinaitsolution.telesoin.federation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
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
import org.springframework.mock.web.MockHttpServletResponse;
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
 * Identité numérique citoyenne de bout en bout contre la <strong>doublure VINA</strong> du service gouvernemental — un
 * Keycloak réel, royaume {@code citoyen-simule} du bac à sable — et un PostgreSQL réel (US-649, US-651, ADR-0264;
 * devis 18.1, 18.2, 18.4, 18.12).
 *
 * <p>L'usager active son compte par la preuve de l'invitation (lien, code de remise, date de naissance), puis
 * s'authentifie chez le fournisseur : la liaison iss + sub s'établit alors, et seulement alors. Il se connecte ensuite
 * par la même identité, sans second facteur, quand le niveau de garantie attesté ({@code acr}) atteint le minimum de
 * l'établissement. <strong>Ce n'est pas le SQIN</strong> : l'entente avec le MCN, le protocole et les attributs réels
 * restent à confirmer (⛔).
 */
@AutoConfigureMockMvc
@Import(IdentiteNumeriqueSurKeycloakTest.Doublures.class)
@DisplayName("Identité numérique citoyenne contre la doublure Keycloak et PostgreSQL réels (US-649, ADR-0264)")
class IdentiteNumeriqueSurKeycloakTest extends SurPostgresReel {

    static final String RETOUR = "https://telesoin.essai/api/session/identite-numerique/retour";
    private static final String ROYAUME = "citoyen-simule";
    private static final String SECRET = "bac-a-sable-secret-citoyen-simule-non-confidentiel";
    private static final String NAISSANCE = "1948-05-31";
    private static final String NIVEAU = "urn:vina:sqin-simule:garantie:";
    private static final String SUJET_GARANTIE_3 = "c1717e00-0000-4000-8000-00000000a003";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final Pattern FORMULAIRE = Pattern.compile("<form[^>]*id=\"kc-form-login\"[^>]*action=\"([^\"]+)\"");
    private static GenericContainer<?> keycloak;
    private static IdentifiantEtablissement etablissement;

    @TestConfiguration
    static class Doublures {

        /** Le secret du client, tel que l'orchestrateur le fournirait par l'environnement. */
        @Bean
        @Primary
        CoffreDeSecrets coffreDuBacASable() {
            return reference -> "OIDC_CITOYEN".equals(reference.nomDeVariable()) ? Optional.of(SECRET)
                    : Optional.empty();
        }
    }

    @SuppressWarnings("resource") // conteneur de la JVM, arrêté par Testcontainers (Ryuk) à la sortie
    static synchronized GenericContainer<?> keycloak() {
        if (keycloak == null) {
            Path dossier = Path.of("..", "..", "bac-a-sable", "keycloak-entra").toAbsolutePath().normalize();
            keycloak = new GenericContainer<>(FederationEntraSurKeycloakTest.IMAGE)
                    .withCopyFileToContainer(MountableFile.forHostPath(dossier.resolve("citoyen-simule-realm.json")),
                            "/opt/keycloak/data/import/citoyen-simule-realm.json")
                    .withCommand("start-dev", "--import-realm")
                    .withExposedPorts(8080)
                    .waitingFor(Wait.forHttp("/realms/" + ROYAUME + "/.well-known/openid-configuration")
                            .forPort(8080).withStartupTimeout(Duration.ofMinutes(8)));
            keycloak.start();
        }
        return keycloak;
    }

    static String emetteur() {
        return "http://localhost:" + keycloak().getMappedPort(8080) + "/realms/" + ROYAUME;
    }

    @DynamicPropertySource
    static void federation(DynamicPropertyRegistry registre) {
        registre.add("telesoin.identite-numerique.retour", () -> RETOUR);
        registre.add("telesoin.federation.retour-application", () -> "/connexion");
        registre.add("telesoin.identite-numerique.retour-activation", () -> "/activation");
        registre.add("telesoin.federation.reseaux-internes-permis", () -> "true");
    }

    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void preparer() throws Exception {
        if (etablissement != null) {
            return;
        }
        etablissement = nouvelEtablissement();
        String corps = JSON.writeValueAsString(Map.of("libelle", "VINA Identité citoyenne (simulation)",
                "emetteur", emetteur(), "identifiantClient", "telesoin", "referenceDuSecret", "env:OIDC_CITOYEN",
                "portees", java.util.List.of(), "niveauxDeGarantie",
                java.util.List.of(NIVEAU + 1, NIVEAU + 2, NIVEAU + 3), "garantieMinimale", NIVEAU + 2,
                "active", true));
        MockHttpServletResponse reponse = mvc.perform(depuis(comme(put(
                "/api/exploitation/etablissements/{code}/federation-citoyenne", etablissement.code()),
                "ROLE_TS_SUPER_ADMIN").content(corps))).andReturn().getResponse();
        assertThat(reponse.getStatus()).as(reponse.getContentAsString()).isEqualTo(200);
    }

    // ---------------------------------------------------------------- aide

    private static MockHttpServletRequestBuilder depuis(MockHttpServletRequestBuilder requete) {
        ThreadLocalRandom alea = ThreadLocalRandom.current();
        String adresse = "10.%d.%d.%d".formatted(alea.nextInt(256), alea.nextInt(256), alea.nextInt(1, 255));
        return requete.with(demande -> {
            demande.setRemoteAddr(adresse);
            return demande;
        });
    }

    private static MockHttpServletRequestBuilder comme(MockHttpServletRequestBuilder requete, String role) {
        return requete.header("X-Telesoin-Utilisateur", "essai.649." + role.toLowerCase())
                .header("X-Telesoin-Etablissement", etablissement.code()).header("X-Telesoin-Roles", role)
                .header("Accept-Language", "fr-CA").contentType(MediaType.APPLICATION_JSON);
    }

    private JsonNode lire(MockHttpServletRequestBuilder requete, int attendu) throws Exception {
        MockHttpServletResponse reponse = mvc.perform(depuis(requete)).andReturn().getResponse();
        String corps = reponse.getContentAsString(StandardCharsets.UTF_8);
        assertThat(reponse.getStatus()).as(corps).isEqualTo(attendu);
        return corps.isEmpty() ? JSON.nullNode() : JSON.readTree(corps);
    }

    private static String nam() {
        String debut = "IDNU%02d%02d%02d".formatted(ThreadLocalRandom.current().nextInt(50, 100),
                ThreadLocalRandom.current().nextInt(1, 13), ThreadLocalRandom.current().nextInt(1, 29));
        return IntStream.rangeClosed(0, 99).mapToObj(fin -> debut + "%02d".formatted(fin))
                .filter(NumeroAssuranceMaladie::estValide).findFirst().orElseThrow();
    }

    private String valeur(String type, String code) throws Exception {
        for (JsonNode valeur : lire(comme(get("/api/referentiels/" + type), "ROLE_TS_PILOTAGE"), 200)) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    /** Le lien et le code de remise, comme l'usager les reçoit. */
    record Recue(String usager, String jeton, String code) {
    }

    private Recue inviter() throws Exception {
        String usager = lire(comme(post("/api/registre-usagers"), "ROLE_TS_INSCRIPTION").content(JSON
                .writeValueAsString(Map.of("nam", nam(), "nom", "Tremblay", "prenom", "Rita", "dateDeNaissance",
                        NAISSANCE))), 201).get("identifiant").asString();
        lire(comme(post("/api/registre-usagers/" + usager + "/consentements-par-finalite"), "ROLE_TS_INTERVENANT")
                .content(JSON.writeValueAsString(Map.of("finalite", valeur("finalite-de-consentement", "PORTAIL"),
                        "nature", "ACCORD", "moyen", valeur("moyen-de-recueil-du-consentement", "VERBAL_EN_PERSONNE"),
                        "versionDuTexte", "PORTAIL v1"))), 201);
        JsonNode remise = lire(comme(post("/api/registre-usagers/" + usager + "/portail/invitations"),
                "ROLE_TS_INTERVENANT").content(JSON.writeValueAsString(Map.of("nature", "USAGER"))), 201);
        return new Recue(usager, remise.get("lienDActivation").asString().substring("/activation#jeton=".length()),
                remise.get("codeDeRemise").asString());
    }

    /** Départ chez Télésoin : l'adresse d'autorisation et la session qui retient l'aller-retour. */
    record Depart(URI adresse, MockHttpSession session) {
    }

    private Depart demarrerLActivation(Recue recue) throws Exception {
        MvcResult depart = mvc.perform(depuis(post("/api/activation/identite-numerique")
                .contentType(MediaType.APPLICATION_JSON).content(JSON.writeValueAsString(Map.of("jeton",
                        recue.jeton(), "code", recue.code(), "dateDeNaissance", NAISSANCE))))).andReturn();
        assertThat(depart.getResponse().getStatus()).as(depart.getResponse().getContentAsString()).isEqualTo(200);
        return new Depart(URI.create(JSON.readTree(depart.getResponse().getContentAsString()).get("adresse")
                .asString()), (MockHttpSession) depart.getRequest().getSession(false));
    }

    private Depart demarrerLaConnexion() throws Exception {
        MvcResult depart = mvc.perform(depuis(get("/api/session/identite-numerique/depart")
                .param("etablissement", etablissement.code()))).andReturn();
        assertThat(depart.getResponse().getStatus()).isEqualTo(200);
        return new Depart(URI.create(JSON.readTree(depart.getResponse().getContentAsString()).get("adresse")
                .asString()), (MockHttpSession) depart.getRequest().getSession(false));
    }

    private MvcResult revenir(Depart depart, String citoyen) throws Exception {
        MvcResult fin = mvc.perform(depuis(get("/api/session/identite-numerique/retour?"
                + chezKeycloak(depart.adresse(), citoyen).getRawQuery()).session(depart.session()))).andReturn();
        assertThat(fin.getResponse().getStatus()).as(() -> String.valueOf(fin.getResolvedException()))
                .isEqualTo(302);
        return fin;
    }

    /** Ce que ferait le navigateur chez le fournisseur simulé : suivre, remplir le formulaire, rendre le retour. */
    static URI chezKeycloak(URI autorisation, String utilisateur) throws Exception {
        HttpClient navigateur = HttpClient.newBuilder()
                .cookieHandler(new FederationEntraSurKeycloakTest.TemoinsDUnNavigateurLocal())
                .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofSeconds(10)).build();
        HttpResponse<String> page = navigateur.send(HttpRequest.newBuilder(autorisation).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(page.statusCode()).as(page.body()).isEqualTo(200);
        assertThat(page.body()).as("la doublure se dit simulation, jamais service gouvernemental")
                .contains("SIMULATION");
        Matcher action = FORMULAIRE.matcher(page.body());
        assertThat(action.find()).as("formulaire de connexion de Keycloak").isTrue();
        String formulaire = "username=" + URLEncoder.encode(utilisateur, StandardCharsets.UTF_8) + "&password="
                + URLEncoder.encode(FederationEntraSurKeycloakTest.MOT_DE_PASSE, StandardCharsets.UTF_8)
                + "&credentialId=";
        HttpResponse<String> soumis = navigateur.send(HttpRequest.newBuilder(
                        URI.create(action.group(1).replace("&amp;", "&")))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulaire)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(soumis.statusCode()).as(soumis.body()).isEqualTo(302);
        URI retour = URI.create(soumis.headers().firstValue("Location").orElseThrow());
        assertThat(retour.toString()).startsWith(RETOUR);
        return retour;
    }

    private int liaisonsDe(String sujet) {
        return jdbc.queryForObject("select count(*) from liaison_identite_numerique where etablissement = ? and "
                + "sujet = ?", Integer.class, etablissement.code(), sujet);
    }

    // ---------------------------------------------------------------- essais

    @Test
    @DisplayName("le départ demande openid seul, le code d'autorisation, PKCE S256, un état et un nonce")
    void depart() throws Exception {
        Map<String, String> parametres = FederationEntraSurKeycloakTest.parametres(demarrerLaConnexion().adresse());
        assertThat(parametres).containsEntry("response_type", "code").containsEntry("scope", "openid")
                .containsEntry("code_challenge_method", "S256").containsEntry("redirect_uri", RETOUR);
        assertThat(parametres.get("state")).hasSizeGreaterThanOrEqualTo(32);
        assertThat(parametres.get("nonce")).hasSizeGreaterThanOrEqualTo(32);
        assertThat(lire(get("/api/session/identite-numerique"), 200).toString())
                .contains(etablissement.code(), "VINA Identité citoyenne (simulation)");
    }

    @Test
    @DisplayName("activation puis connexion : la liaison iss + sub s'établit à l'activation, la garantie 3 suffit")
    void activationPuisConnexion() throws Exception {
        Recue recue = inviter();
        MvcResult activee = revenir(demarrerLActivation(recue), "citoyen.garantie3");
        assertThat(activee.getResponse().getRedirectedUrl()).isEqualTo("/activation?identite-numerique=activee");
        Map<String, Object> liaison = jdbc.queryForMap("select emetteur, sujet, compte from "
                + "liaison_identite_numerique where etablissement = ? and sujet = ?", etablissement.code(),
                SUJET_GARANTIE_3);
        assertThat(liaison).containsEntry("emetteur", emetteur());
        assertThat(jdbc.queryForObject("select count(*) from liaison_institutionnelle where sujet = ?", Integer.class,
                SUJET_GARANTIE_3)).as("la porte du personnel ne voit rien de la liaison citoyenne").isZero();

        MvcResult connexion = revenir(demarrerLaConnexion(), "citoyen.garantie3");
        assertThat(connexion.getResponse().getRedirectedUrl()).isEqualTo("/connexion?identite-numerique=ok");
        MockHttpServletResponse session = mvc.perform(get("/api/session")
                .session((MockHttpSession) connexion.getRequest().getSession(false))).andReturn().getResponse();
        assertThat(session.getStatus()).isEqualTo(200);
        JsonNode vue = JSON.readTree(session.getContentAsString(StandardCharsets.UTF_8));
        assertThat(vue.get("identifiant").asString()).as("la session est celle de l'usager de la fiche invitée")
                .isEqualTo(recue.usager());
        assertThat(jdbc.queryForObject("select count(*) from compte_utilisateur where identifiant = ?",
                Integer.class, liaison.get("compte"))).isOne();
        assertThat(vue.get("etablissement").asString()).isEqualTo(etablissement.code());
        assertThat(vue.get("roles").toString()).isEqualTo("[\"ROLE_TS_USAGER\"]");

        // La même identité ne se lie pas une seconde fois, même par une autre invitation valable.
        assertThat(revenir(demarrerLActivation(inviter()), "citoyen.garantie3").getResponse().getRedirectedUrl())
                .isEqualTo("/activation?identite-numerique=deja-liee");
    }

    @Test
    @DisplayName("garantie 1 sous le minimum : l'activation est refusée et rien n'est lié; non liée : connexion refusée")
    void garantieInsuffisanteEtNonLiee() throws Exception {
        Recue recue = inviter();
        assertThat(revenir(demarrerLActivation(recue), "citoyen.garantie1").getResponse().getRedirectedUrl())
                .isEqualTo("/activation?identite-numerique=garantie-insuffisante");
        assertThat(liaisonsDe("c1717e00-0000-4000-8000-00000000a001")).isZero();
        // L'invitation n'a pas été consommée : elle s'active encore, ici avec la garantie 2 (le minimum).
        assertThat(revenir(demarrerLActivation(recue), "citoyen.garantie2").getResponse().getRedirectedUrl())
                .isEqualTo("/activation?identite-numerique=activee");

        assertThat(revenir(demarrerLaConnexion(), "citoyen.sans-niveau").getResponse().getRedirectedUrl())
                .isEqualTo("/connexion?identite-numerique=non-liee");
    }

    @Test
    @DisplayName("le jeton de la doublure : sub stable, acr porteur du niveau, aucune revendication nominative")
    void formeDuJeton() throws Exception {
        String verificateur = "v".repeat(43) + "-bac-a-sable";
        String defi = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(java.security.MessageDigest
                .getInstance("SHA-256").digest(verificateur.getBytes(StandardCharsets.US_ASCII)));
        URI autorisation = URI.create(emetteur() + "/protocol/openid-connect/auth?response_type=code"
                + "&client_id=telesoin&scope=openid&state=" + "s".repeat(40) + "&nonce=" + "n".repeat(40)
                + "&code_challenge=" + defi + "&code_challenge_method=S256&redirect_uri="
                + URLEncoder.encode(RETOUR, StandardCharsets.UTF_8));
        String code = FederationEntraSurKeycloakTest.parametres(chezKeycloak(autorisation, "citoyen.garantie3"))
                .get("code");
        String formulaire = "grant_type=authorization_code&client_id=telesoin&client_secret=" + SECRET + "&code="
                + URLEncoder.encode(code, StandardCharsets.UTF_8) + "&code_verifier=" + verificateur
                + "&redirect_uri=" + URLEncoder.encode(RETOUR, StandardCharsets.UTF_8);
        HttpResponse<String> reponse = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                        URI.create(emetteur() + "/protocol/openid-connect/token"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(formulaire)).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(reponse.statusCode()).as(reponse.body()).isEqualTo(200);
        String jeton = JSON.readTree(reponse.body()).get("id_token").asString();
        JsonNode revendications = JSON.readTree(java.util.Base64.getUrlDecoder().decode(jeton.split("\\.")[1]));
        assertThat(revendications.get("sub").asString()).isEqualTo(SUJET_GARANTIE_3);
        assertThat(revendications.get("acr").asString()).isEqualTo(NIVEAU + 3);
        assertThat(revendications.has("email") || revendications.has("name") || revendications.has("given_name")
                || revendications.has("preferred_username")).as("minimisation (devis 18.2)").isFalse();
    }
}
