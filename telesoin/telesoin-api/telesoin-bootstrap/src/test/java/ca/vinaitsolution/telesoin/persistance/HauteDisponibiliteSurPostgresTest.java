package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.ApplicationTelesoin;
import ca.vinaitsolution.telesoin.OrdonnanceurDesCompteursDeDebit;
import ca.vinaitsolution.telesoin.application.analytique.TentativesDuFlux;
import ca.vinaitsolution.telesoin.application.debit.ConsommerUnQuota;
import ca.vinaitsolution.telesoin.domain.debit.Quota;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.ValiditeDesSessions;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.javacrumbs.shedlock.core.LockConfiguration;
import net.javacrumbs.shedlock.core.LockProvider;
import net.javacrumbs.shedlock.core.SimpleLock;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;

/**
 * Deux instances de l'API sur une même base PostgreSQL (Devis 17.5, 19.2; ADR-0049).
 *
 * <p>L'instance A est le contexte de l'essai; l'instance B est une seconde application complète,
 * démarrée sur la même base, avec son propre serveur. Rien ne relie les deux que la base : ce que
 * l'une voit de l'autre, elle l'a lu en base. C'est la démonstration attendue — une session ouverte sur
 * A sert sur B et se ferme sur B pour A; un verrou de tâche pris par A tient B à l'écart; un quota
 * entamé sur A est épuisé sur B; le frein du flux analytique nourri sur A freine sur B (ADR-0210).
 * L'infrastructure redondante elle-même (répartiteur, zones) relève de l'hébergeur et n'est pas éprouvée ici.
 */
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.autoconfigure.exclude=",
        "telesoin.debit.compteur=partage",
        "telesoin.securite.entetes-de-developpement=false",
        "telesoin.supervision.jeton=" + HauteDisponibiliteSurPostgresTest.JETON})
@AutoConfigureMetrics
@DisplayName("Haute disponibilité : deux instances sur PostgreSQL (ADR-0049)")
class HauteDisponibiliteSurPostgresTest extends SurPostgresReel {

    static final String JETON = "jeton-de-supervision-d-essai";
    private static final String MOT_DE_PASSE = "Telesoin2026!";

    private static ConfigurableApplicationContext instanceB;
    private static TestRestTemplate httpB;

    @Autowired private TestRestTemplate http;
    @Autowired private Environment environnement;
    @Autowired private DepotComptes comptes;
    @Autowired private EmpreinteMotDePasse empreintes;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private LockProvider verrous;
    @Autowired private ConsommerUnQuota quotas;
    @Autowired private ValiditeDesSessions validite;
    @Autowired private OrdonnanceurDesCompteursDeDebit ordonnanceur;
    @Autowired private TentativesDuFlux tentativesDuFlux;

    /**
     * Démarre l'instance B une fois, sur la base de A. Les réglages passent en arguments de ligne de
     * commande : ils doivent l'emporter sur ceux du profil, comme ceux de l'essai l'emportent pour A.
     */
    @BeforeEach
    void demarrerLInstanceB() {
        if (instanceB != null) {
            return;
        }
        instanceB = new SpringApplicationBuilder(ApplicationTelesoin.class)
                .profiles("test-postgres")
                .run("--spring.datasource.url=" + environnement.getProperty("spring.datasource.url"),
                        "--spring.datasource.username=" + environnement.getProperty("spring.datasource.username"),
                        "--spring.datasource.password=" + environnement.getProperty("spring.datasource.password"),
                        "--spring.datasource.driver-class-name=org.postgresql.Driver",
                        "--spring.liquibase.enabled=false",
                        "--spring.autoconfigure.exclude=",
                        "--telesoin.debit.compteur=partage",
                        "--telesoin.securite.entetes-de-developpement=false",
                        "--server.port=0");
        int portB = ((WebServerApplicationContext) instanceB).getWebServer().getPort();
        httpB = new TestRestTemplate();
        httpB.setUriTemplateHandler(new org.springframework.web.util.DefaultUriBuilderFactory(
                "http://127.0.0.1:" + portB));
    }

    @AfterAll
    static void arreterLInstanceB() {
        if (instanceB != null) {
            instanceB.close();
            instanceB = null;
        }
    }

    private String compte() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String identifiant = "inf.ha." + ici.code().toLowerCase();
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, ici,
                "Compte d'essai", Set.of(Role.ROLE_TS_INTERVENANT), empreintes.calculer(MOT_DE_PASSE), false),
                Instant.now()));
        return identifiant;
    }

    private static String temoin(ResponseEntity<?> reponse, String nom) {
        return reponse.getHeaders().getOrEmpty(HttpHeaders.SET_COOKIE).stream()
                .map(valeur -> valeur.split(";", 2)[0])
                .filter(valeur -> valeur.startsWith(nom + "="))
                .findFirst().orElseThrow();
    }

    /** Ouvre une session par mot de passe sur A, et rend le témoin tel que le navigateur le renverrait. */
    private String seConnecterSurA(String identifiant) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> reponse = http.exchange("/api/session", HttpMethod.POST, new HttpEntity<>("""
                {"identifiant":"%s","motDePasse":"%s"}""".formatted(identifiant, MOT_DE_PASSE), entetes), String.class);
        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        return temoin(reponse, "JSESSIONID");
    }

    private static ResponseEntity<String> lire(TestRestTemplate client, String temoin) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.add(HttpHeaders.COOKIE, temoin);
        return client.exchange("/api/session", HttpMethod.GET, new HttpEntity<>(entetes), String.class);
    }

    @Test
    @DisplayName("une session ouverte sur A sert sur B, et se ferme sur B pour A")
    void sessionPartagee() {
        String identifiant = compte();
        String temoin = seConnecterSurA(identifiant);

        ResponseEntity<String> surB = lire(httpB, temoin);
        assertThat(surB.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(surB.getBody()).contains(identifiant);
        assertThat(jdbc.queryForObject("select count(*) from spring_session where principal_name = ?", Long.class,
                identifiant)).as("la session est en base, au nom du seul identifiant").isEqualTo(1);

        String identifiantDeSession = new String(Base64.getDecoder().decode(temoin.substring("JSESSIONID=".length())),
                StandardCharsets.UTF_8);
        MockHttpSession copieTenueParA = new MockHttpSession(null, identifiantDeSession);
        assertThat(validite.enCours(copieTenueParA, Instant.now())).isTrue();

        String jeton = temoin(surB, "XSRF-TOKEN").substring("XSRF-TOKEN=".length());
        HttpHeaders fermeture = new HttpHeaders();
        fermeture.add(HttpHeaders.COOKIE, temoin + "; XSRF-TOKEN=" + jeton);
        fermeture.add("X-XSRF-TOKEN", jeton);
        assertThat(httpB.exchange("/api/session", HttpMethod.DELETE, new HttpEntity<>(fermeture), String.class)
                .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

        assertThat(lire(http, temoin).getStatusCode()).as("A ne sert plus la session fermée sur B")
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(validite.enCours(copieTenueParA, Instant.now()))
                .as("une connexion temps réel ouverte sur A perd sa session fermée sur B").isFalse();
    }

    @Test
    @DisplayName("l'application installée reçoit un témoin daté; le navigateur, un témoin qui s'efface à sa fermeture")
    void temoinSelonLeClient() {
        assertThat(temoinPose(null)).doesNotContainIgnoringCase("Max-Age");
        assertThat(temoinPose("application-installee")).contains("Max-Age=28800").contains("HttpOnly");
    }

    private String temoinPose(String client) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.setContentType(MediaType.APPLICATION_JSON);
        if (client != null) {
            entetes.add("X-Telesoin-Client", client);
        }
        return http.exchange("/api/session", HttpMethod.POST, new HttpEntity<>("""
                        {"identifiant":"%s","motDePasse":"%s"}""".formatted(compte(), MOT_DE_PASSE), entetes), String.class)
                .getHeaders().getOrEmpty(HttpHeaders.SET_COOKIE).stream()
                .filter(valeur -> valeur.startsWith("JSESSIONID=")).findFirst().orElseThrow();
    }

    @Test
    @DisplayName("un verrou de tâche planifiée pris par A tient B à l'écart, jusqu'à sa libération")
    void verrouPartage() {
        LockProvider verrousDeB = instanceB.getBean(LockProvider.class);
        LockConfiguration tache = new LockConfiguration(Instant.now(), "essai-" + UUID.randomUUID(),
                Duration.ofMinutes(1), Duration.ZERO);

        Optional<SimpleLock> deA = verrous.lock(tache);
        assertThat(deA).isPresent();
        assertThat(verrousDeB.lock(tache)).as("B ne prend pas le verrou tenu par A").isEmpty();

        deA.orElseThrow().unlock();
        Optional<SimpleLock> deB = verrousDeB.lock(tache);
        assertThat(deB).as("libéré par A, le verrou est à B").isPresent();
        deB.orElseThrow().unlock();
    }

    @Test
    @DisplayName("une tâche planifiée passée sur A ne repasse pas sur B tant que son verrou tient")
    void tachePlanifieeUneSeuleFois() {
        ordonnanceur.oublierLesFenetresCloses();
        Instant longtemps = Instant.parse("2001-01-01T00:00:00Z");
        jdbc.update("insert into compteur_de_debit (cle, debut_fenetre, fin_fenetre, nombre) values (?, ?, ?, 1)",
                "fenetre-close-" + UUID.randomUUID(), Timestamp.from(longtemps),
                Timestamp.from(longtemps.plusSeconds(60)));

        instanceB.getBean(OrdonnanceurDesCompteursDeDebit.class).oublierLesFenetresCloses();

        assertThat(jdbc.queryForObject("select count(*) from verrou_ordonnanceur where nom = "
                + "'oublier-les-fenetres-de-quota-closes' and verrouille_jusqua > timezone('utc', now())", Long.class))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from compteur_de_debit where fin_fenetre <= ?", Long.class,
                Timestamp.from(longtemps.plusSeconds(60))))
                .as("B n'a pas exécuté la purge : le verrou pris par A tenait encore").isEqualTo(1);
    }

    @Test
    @DisplayName("un quota entamé sur A s'épuise sur B; la base n'en garde que l'empreinte")
    void quotaPartage() {
        String marque = UUID.randomUUID().toString();
        String client = "essai:" + marque;
        Quota deux = new Quota(2, Duration.ofMinutes(1));
        ConsommerUnQuota quotasDeB = instanceB.getBean(ConsommerUnQuota.class);

        assertThat(quotas.consommer(client, deux).acceptee()).isTrue();
        assertThat(quotasDeB.consommer(client, deux).acceptee()).isTrue();
        assertThat(quotas.consommer(client, deux).acceptee()).isFalse();
        assertThat(jdbc.queryForObject("select count(*) from compteur_de_debit where cle like ?", Long.class,
                "%" + marque + "%")).isZero();
    }

    @Test
    @DisplayName("le frein du flux analytique, nourri sur A, freine aussi sur B (ADR-0210)")
    void freinDuFluxPartage() {
        String compte = "bi_ha_" + UUID.randomUUID().toString().substring(0, 8);
        TentativesDuFlux deB = instanceB.getBean(TentativesDuFlux.class);

        for (int essai = 0; essai < 5; essai++) {
            tentativesDuFlux.echec(compte);
        }

        assertThat(deB.attente(compte)).as("B voit les cinq échecs constatés par A").isPresent();
        tentativesDuFlux.reussite(compte);
        assertThat(deB.attente(compte)).isEmpty();
    }

    @Test
    @DisplayName("chaque réponse de l'API porte sa version et le quota du client")
    void entetesDeLApi() {
        ResponseEntity<String> reponse = http.getForEntity("/api/session", String.class);

        assertThat(reponse.getHeaders().getFirst("Api-Version")).isEqualTo("1");
        assertThat(reponse.getHeaders().getFirst("RateLimit-Limit")).isEqualTo("1000000");
        assertThat(reponse.getHeaders().getFirst("RateLimit-Remaining")).isNotBlank();
    }

    @Test
    @DisplayName("les métriques par point d'entrée ne sont servies qu'au porteur du jeton de supervision")
    void metriques() {
        http.getForEntity("/api/session", String.class);
        assertThat(http.getForEntity("/actuator/prometheus", String.class).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);

        HttpHeaders porteur = new HttpHeaders();
        porteur.setBearerAuth(JETON);
        ResponseEntity<String> metriques = http.exchange("/actuator/prometheus", HttpMethod.GET,
                new HttpEntity<>(porteur), String.class);

        assertThat(metriques.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(metriques.getBody()).contains("http_server_requests_seconds_count")
                .contains("uri=\"/api/session\"").contains("http_server_requests_seconds_bucket")
                .contains("application=\"telesoin-api\"");
    }

    @Test
    @DisplayName("les sondes de vie et de disponibilité répondent sans authentification ni détail")
    void sondes() {
        ResponseEntity<String> disponibilite = http.getForEntity("/actuator/health/readiness", String.class);
        ResponseEntity<String> vie = http.getForEntity("/actuator/health/liveness", String.class);

        assertThat(disponibilite.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(disponibilite.getBody()).contains("UP").doesNotContain("postgres");
        assertThat(vie.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
