package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteOracle;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.convention.TestBean;

/**
 * US-609-i-1 (ADR-0260) — l'API entière démarre sur Oracle Database 23ai : le journal Liquibase d'Oracle s'applique
 * sur une base neuve, Hibernate valide chaque entité contre le schéma ({@code ddl-auto: validate}), et un parcours
 * HTTP réel écrit et relit usager, demande et tâche.
 *
 * <p>Profil {@code oracle} par-dessus {@code test-postgres}, comme {@code DemarrageSurSqlServerTest}. Un seul compte au
 * sous-lot i-1, et un cloisonnement substitué ({@link ApplicationSurOracle}) : l'isolation par VPD et le compte
 * d'exécution séparé arrivent au sous-lot i-2, avec leur propre essai.
 */
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"test-postgres", "oracle"})
@DisplayName("Démarrage de l'API sur Oracle et parcours HTTP (US-609-i-1)")
class DemarrageSurOracleTest extends SurOracleReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String ICI = "SQ-CN";
    private static final String AILLEURS = "SQ-AT";

    @TestBean(name = "cloisonnementDeLaBase",
            methodName = "ca.vinaitsolution.telesoin.persistance.ApplicationSurOracle#cloisonnementSansVpd")
    private CloisonnementDeLaBase cloisonnement;

    @Autowired
    private TestRestTemplate client;

    @Autowired
    private DepotEpisodesSuivi episodes;

    @Autowired
    private DialecteSql dialecteDeLApplication;

    @DynamicPropertySource
    static void configurerLaSource(DynamicPropertyRegistry registre) {
        brancherLApplication(registre);
    }

    private static HttpHeaders comme(String etablissement, String utilisateur, String roles) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", utilisateur);
        entetes.set("X-Telesoin-Etablissement", etablissement);
        entetes.set("X-Telesoin-Roles", roles);
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    private static HttpHeaders inscription(String etablissement) {
        return comme(etablissement, "essai.inscription", "ROLE_TS_INSCRIPTION,ROLE_TS_INTERVENANT");
    }

    private ResponseEntity<String> appeler(HttpMethod methode, String chemin, HttpHeaders entetes, Object corps) {
        try {
            String texte = corps == null ? null : JSON.writeValueAsString(corps);
            return client.exchange(chemin, methode, new HttpEntity<>(texte, entetes), String.class);
        } catch (tools.jackson.core.JacksonException illisible) {
            throw new AssertionError(illisible);
        }
    }

    private JsonNode lire(ResponseEntity<String> reponse, HttpStatus attendu) throws Exception {
        assertThat(reponse.getStatusCode()).as(reponse.getBody()).isEqualTo(attendu);
        return JSON.readTree(reponse.getBody());
    }

    private String valeur(String type, String code) throws Exception {
        for (JsonNode valeur : lire(appeler(HttpMethod.GET, "/api/referentiels/" + type, inscription(ICI), null),
                HttpStatus.OK)) {
            if (valeur.get("code").asString().equals(code)) {
                return valeur.get("id").asString();
            }
        }
        throw new AssertionError("valeur absente : " + type + "/" + code);
    }

    @Test
    @DisplayName("le SGBD servi est Oracle : dialecte de la configuration, journal d'Oracle appliqué en entier")
    void journalApplique() {
        assertThat(dialecteDeLApplication).isInstanceOf(DialecteOracle.class);
        assertThat(jdbc().queryForObject("select count(*) from user_tables where table_name not like 'DATABASECHANGELOG%'",
                Integer.class)).as("tables du schéma métier, compteur de débit compris").isGreaterThan(340);
        assertThat(jdbc().queryForObject("select count(*) from databasechangelog where filename like '%/oracle/%'",
                Integer.class)).as("changesets 400 (346), 401 (2), 402 (42) et 403 (328)").isEqualTo(718);
    }

    @Test
    @DisplayName("un compte de démonstration ouvre sa session : mot de passe, rôles et établissement lus sur Oracle")
    void ouvertureDeSession() throws Exception {
        HttpHeaders entetes = new HttpHeaders();
        entetes.setContentType(MediaType.APPLICATION_JSON);
        JsonNode session = lire(appeler(HttpMethod.POST, "/api/session", entetes,
                Map.of("identifiant", "inf.tremblay", "motDePasse", "Telesoin2026!")), HttpStatus.OK);

        assertThat(session.path("etablissement").asString()).isEqualTo(ICI);
        assertThat(session.path("roles")).anySatisfy(role -> assertThat(role.asString()).isEqualTo("ROLE_TS_INTERVENANT"));
        assertThat(appeler(HttpMethod.POST, "/api/session", entetes,
                Map.of("identifiant", "inf.tremblay", "motDePasse", "mauvais")).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("usager, demande et tâche s'écrivent et se relisent sur Oracle; un autre établissement n'en voit rien")
    void parcours() throws Exception {
        String nam = SurPostgresReel.numeroDAssuranceMaladie().valeur();
        String usager = lire(appeler(HttpMethod.POST, "/api/registre-usagers", inscription(ICI),
                Map.of("nam", nam, "nom", "Oracle", "prenom", "Rose", "dateDeNaissance", "1948-03-12")),
                HttpStatus.CREATED).get("identifiant").asString();

        Instant recue = Instant.now().minus(Duration.ofHours(2));
        String demande = lire(appeler(HttpMethod.POST, "/api/demandes", inscription(ICI), Map.of(
                "usager", usager, "service", valeur("service-offert", "SOINS_INFIRMIERS"),
                "programme", valeur("programme", "SAPA"), "territoire", "NORD",
                "provenance", valeur("provenance-de-demande", "CENTRE_HOSPITALIER"),
                "priorite", valeur("priorite-de-demande", "URGENTE"), "objet", "Soins de plaie",
                "equipe", "ea000000-0000-4000-8000-000000000001", "recueA", recue.toString())),
                HttpStatus.CREATED).get("identifiant").asString();

        IdentifiantEtablissement ici = new IdentifiantEtablissement(ICI);
        cloisonnement.restreindreA(ici, () -> {
            episodes.enregistrer(EpisodeSuivi.activer(new OuvertureEpisode(
                    new IdentifiantUsager(UUID.fromString(usager)), ici, "MPOC", 1, null), Instant.now(), "essai"));
            return null;
        });

        String tache = lire(appeler(HttpMethod.POST, "/api/taches", inscription(ICI), Map.of("usager", usager,
                "libelle", "Rappeler pour le pansement", "echeance", Instant.now().plus(Duration.ofDays(2)).toString())),
                HttpStatus.CREATED).get("identifiant").asString();

        assertThat(lire(appeler(HttpMethod.GET, "/api/registre-usagers/" + usager, inscription(ICI), null),
                HttpStatus.OK).path("nom").asString()).isEqualTo("Oracle");
        assertThat(lire(appeler(HttpMethod.GET, "/api/demandes/" + demande, inscription(ICI), null), HttpStatus.OK)
                .toString()).contains(demande, "Soins de plaie", usager);
        assertThat(appeler(HttpMethod.GET, "/api/taches", inscription(ICI), null).getBody()).contains(tache);
        assertThat(jdbc().queryForObject("select count(*) from usager where identifiant = ?", Integer.class,
                new DialecteOracle().versBase(UUID.fromString(usager)))).as("rangé en raw(16)").isEqualTo(1);

        // Le filtrage par établissement des dépôts, sans la VPD : la défense en profondeur arrive au sous-lot i-2.
        assertThat(appeler(HttpMethod.GET, "/api/registre-usagers/" + usager, inscription(AILLEURS), null)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(appeler(HttpMethod.GET, "/api/demandes/" + demande, inscription(AILLEURS), null)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(appeler(HttpMethod.GET, "/api/taches", inscription(AILLEURS), null).getBody())
                .doesNotContain(tache);
    }
}
