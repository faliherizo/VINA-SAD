package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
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

/**
 * US-609-g (ADR-0228) — l'API entière démarre sur SQL Server 2022 et sert un parcours par HTTP réel.
 *
 * <p>Profil {@code sqlserver} par-dessus {@code test-postgres} (réglages d'essai : débits, ordonnanceur au repos) : le
 * SGBD est une donnée de configuration, rien d'autre ne change. L'application se connecte sous le compte membre de
 * {@code telesoin_application}, soumis à la Security Policy; ses migrations passent sous l'administrateur, comme
 * l'exploitation sépare compte d'exécution et compte de migration — et la garde du compte d'exécution est exigée.
 *
 * <p>Le parcours : ouverture de session d'un compte de la cohorte de démonstration, inscription d'un usager, demande
 * de service, tâche, relecture; puis l'isolement — un autre établissement ne voit ni l'usager, ni la demande, ni la
 * tâche.
 */
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "telesoin.cloisonnement.compte-d-execution-separe=true")
@ActiveProfiles({"test-postgres", "sqlserver"})
@DisplayName("Démarrage de l'API sur SQL Server et parcours HTTP (US-609-g)")
class DemarrageSurSqlServerTest extends SurSqlServerReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String ICI = "SQ-CN";
    private static final String AILLEURS = "SQ-AT";

    @Autowired
    private TestRestTemplate client;

    @Autowired
    private DepotEpisodesSuivi episodes;

    @Autowired
    private CloisonnementDeLaBase cloisonnement;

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
    @DisplayName("un compte de démonstration ouvre sa session : mot de passe, rôles et établissement lus sur SQL Server")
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
    @DisplayName("usager, demande et tâche s'écrivent et se relisent; un autre établissement n'en voit rien")
    void parcoursEtIsolement() throws Exception {
        String nam = SurPostgresReel.numeroDAssuranceMaladie().valeur();
        String usager = lire(appeler(HttpMethod.POST, "/api/registre-usagers", inscription(ICI),
                Map.of("nam", nam, "nom", "Sqlserveur", "prenom", "Rose", "dateDeNaissance", "1948-03-12")),
                HttpStatus.CREATED).get("identifiant").asString();

        Instant recue = Instant.now().minus(Duration.ofHours(2));
        String demande = lire(appeler(HttpMethod.POST, "/api/demandes", inscription(ICI), Map.of(
                "usager", usager, "service", valeur("service-offert", "SOINS_INFIRMIERS"),
                "programme", valeur("programme", "SAPA"), "territoire", "NORD",
                "provenance", valeur("provenance-de-demande", "CENTRE_HOSPITALIER"),
                "priorite", valeur("priorite-de-demande", "URGENTE"), "objet", "Soins de plaie",
                "equipe", "ea000000-0000-4000-8000-000000000001", "recueA", recue.toString())),
                HttpStatus.CREATED).get("identifiant").asString();

        // Aucune adresse n'ouvre un suivi (ParcoursHttpCompletTest) : posé au dépôt, dans la portée de l'établissement.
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
                HttpStatus.OK).path("nom").asString()).isEqualTo("Sqlserveur");
        JsonNode relue = lire(appeler(HttpMethod.GET, "/api/demandes/" + demande, inscription(ICI), null),
                HttpStatus.OK);
        assertThat(relue.toString()).contains(demande, "Soins de plaie", usager);
        assertThat(appeler(HttpMethod.GET, "/api/taches", inscription(ICI), null).getBody()).contains(tache);

        assertThat(appeler(HttpMethod.GET, "/api/registre-usagers/" + usager, inscription(AILLEURS), null)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(appeler(HttpMethod.GET, "/api/demandes/" + demande, inscription(AILLEURS), null)
                .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(appeler(HttpMethod.GET, "/api/taches", inscription(AILLEURS), null).getBody())
                .doesNotContain(tache);
        assertThat(jdbc().queryForObject("select count(*) from dbo.usager where identifiant = ?", Integer.class,
                UUID.fromString(usager).toString())).as("sans portée, la Security Policy ne rend rien").isZero();
    }

    @Test
    @DisplayName("US-627 — un établissement inscrit reçoit les paires de base de la séparation des tâches, sur SQL Server")
    void pairesDeBaseALInscription() throws Exception {
        String code = "SQ-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        lire(appeler(HttpMethod.POST, "/api/exploitation/etablissements", comme(ICI, "exploitation",
                "ROLE_TS_SUPER_ADMIN"), Map.of("code", code, "nom", "Base " + code)), HttpStatus.CREATED);

        JsonNode paires = lire(appeler(HttpMethod.GET, "/api/administration/roles/incompatibilites",
                comme(code, "admin.base", "ROLE_TS_ADMINISTRATION"), null), HttpStatus.OK);

        assertThat(paires).hasSize(2).allSatisfy(paire ->
                assertThat(paire.path("declareePar").asString()).isEqualTo("plateforme"));
    }
}
