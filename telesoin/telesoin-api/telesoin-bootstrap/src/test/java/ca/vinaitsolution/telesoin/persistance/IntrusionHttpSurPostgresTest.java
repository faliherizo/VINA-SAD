package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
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
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Tests d'intrusion automatisés (cas PT-A à PT-D de {@code docs/XX977349-261102/analyse/02_architecture/13_tests_d_intrusion.md}), menés contre
 * l'API dans sa <strong>configuration de production</strong> : en-têtes d'identité de développement éteints, session
 * serveur, jeton anti-rejeu, sur PostgreSQL réel. Chaque essai réussit quand l'attaque échoue de la façon attendue.
 */
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "telesoin.securite.entetes-de-developpement=false")
@DisplayName("Tests d'intrusion de l'API, en configuration de production (PenTest)")
class IntrusionHttpSurPostgresTest extends SurPostgresReel {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String MOT_DE_PASSE = "Telesoin2026!";

    @Autowired private TestRestTemplate http;
    @Autowired private DepotComptes comptes;
    @Autowired private EmpreinteMotDePasse empreintes;
    @Autowired private DepotUsagers usagers;
    @Autowired private JdbcTemplate jdbc;

    /** Une session ouverte : ses témoins et son jeton anti-rejeu, comme le navigateur les renverrait. */
    private record Session(String temoins, String jeton) {

        HttpHeaders entetes() {
            HttpHeaders entetes = new HttpHeaders();
            entetes.add(HttpHeaders.COOKIE, temoins);
            entetes.add("X-XSRF-TOKEN", jeton);
            entetes.setContentType(MediaType.APPLICATION_JSON);
            return entetes;
        }
    }

    private String compte(IdentifiantEtablissement ou, String prefixe, Role... roles) {
        String identifiant = prefixe + "." + ou.code().toLowerCase();
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, ou,
                "Compte d'essai", Set.of(roles), empreintes.calculer(MOT_DE_PASSE), false), Instant.now()));
        return identifiant;
    }

    private ResponseEntity<String> connexion(String identifiant, String motDePasse) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return http.exchange("/api/session", HttpMethod.POST, new HttpEntity<>("""
                {"identifiant":"%s","motDePasse":"%s"}""".formatted(identifiant, motDePasse), entetes), String.class);
    }

    private Session session(String identifiant) throws Exception {
        ResponseEntity<String> reponse = connexion(identifiant, MOT_DE_PASSE);
        assertThat(reponse.getStatusCode()).as("connexion de " + identifiant).isEqualTo(HttpStatus.OK);
        String temoins = String.join("; ", reponse.getHeaders().getOrDefault(HttpHeaders.SET_COOKIE, List.of())
                .stream().map(temoin -> temoin.split(";", 2)[0]).toList());
        return new Session(temoins, JSON.readTree(reponse.getBody()).path("jetonAntiRejeu").asString());
    }

    private ResponseEntity<String> lire(Session session, String adresse) {
        return http.exchange(adresse, HttpMethod.GET, new HttpEntity<>(session == null ? new HttpHeaders()
                : session.entetes()), String.class);
    }

    private IdentifiantUsager usagerDe(IdentifiantEtablissement ou, String nom) {
        Usager usager = Usager.inscrire(ou, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"), nom,
                "Lucie", LocalDate.of(1948, 5, 31), null, null), SourceUsager.SAISIE_MANUELLE, Instant.now(), "essai");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    @Nested
    @DisplayName("A. Authentification et session")
    class Authentification {

        @Test
        @DisplayName("PT-A01 et PT-A02 : sans session, et avec des en-têtes d'identité forgés, rien ne s'ouvre")
        void sansSessionNiEntetes() {
            assertThat(lire(null, "/api/registre-usagers").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
            HttpHeaders forges = new HttpHeaders();
            forges.add("X-Telesoin-Utilisateur", "admin");
            forges.add("X-Telesoin-Etablissement", "SQ-CN");
            forges.add("X-Telesoin-Roles", "ROLE_TS_SUPER_ADMIN");
            assertThat(http.exchange("/api/exploitation/etablissements", HttpMethod.GET, new HttpEntity<>(forges),
                    String.class).getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        @Test
        @DisplayName("PT-A03 : en-têtes d'un autre établissement ajoutés à une session : l'identité de la session prime")
        void sessionPrime() throws Exception {
            IdentifiantEtablissement ici = nouvelEtablissement();
            IdentifiantEtablissement ailleurs = nouvelEtablissement();
            IdentifiantUsager voisin = usagerDe(ailleurs, "Voisin");
            Session session = session(compte(ici, "inf", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION));
            HttpHeaders entetes = session.entetes();
            entetes.add("X-Telesoin-Etablissement", ailleurs.code());
            entetes.add("X-Telesoin-Roles", "ROLE_TS_SUPER_ADMIN");

            ResponseEntity<String> reponse = http.exchange("/api/registre-usagers/" + voisin.valeur(), HttpMethod.GET,
                    new HttpEntity<>(entetes), String.class);
            assertThat(reponse.getStatusCode().value()).isIn(403, 404);
            assertThat(reponse.getBody()).doesNotContain("Voisin");
        }

        @Test
        @DisplayName("PT-A04 : force brute — même réponse pour compte inconnu et mot de passe faux; verrou après 5 échecs")
        void forceBrute() {
            IdentifiantEtablissement ici = nouvelEtablissement();
            String cible = compte(ici, "cible", Role.ROLE_TS_INTERVENANT);
            ResponseEntity<String> inconnu = connexion("personne." + UUID.randomUUID(), "x");
            ResponseEntity<String> faux = connexion(cible, "mauvais");
            assertThat(faux.getStatusCode()).isEqualTo(inconnu.getStatusCode());
            assertThat(faux.getBody()).isEqualTo(inconnu.getBody());
            for (int essai = 1; essai < CompteUtilisateur.ECHECS_AVANT_VERROUILLAGE; essai++) {
                connexion(cible, "mauvais-" + essai);
            }
            assertThat(connexion(cible, MOT_DE_PASSE).getStatusCode())
                    .as("le bon mot de passe ne passe plus : le compte est verrouillé").isNotEqualTo(HttpStatus.OK);
        }

        @Test
        @DisplayName("PT-A05, PT-A06, PT-A07 : témoin HttpOnly et SameSite; nouvel identifiant à la connexion; "
                + "témoin mort après la fermeture")
        void temoins() throws Exception {
            IdentifiantEtablissement ici = nouvelEtablissement();
            String inf = compte(ici, "inf", Role.ROLE_TS_INTERVENANT);
            String fixe = "JSESSIONID=" + "A".repeat(32);
            HttpHeaders avant = new HttpHeaders();
            avant.add(HttpHeaders.COOKIE, fixe);
            avant.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<String> reponse = http.exchange("/api/session", HttpMethod.POST, new HttpEntity<>("""
                    {"identifiant":"%s","motDePasse":"%s"}""".formatted(inf, MOT_DE_PASSE), avant), String.class);
            String temoin = reponse.getHeaders().get(HttpHeaders.SET_COOKIE).stream()
                    .filter(valeur -> valeur.startsWith("JSESSIONID=")).findFirst().orElseThrow();
            assertThat(temoin).contains("HttpOnly").doesNotStartWith(fixe);
            // Le témoin du jeton anti-rejeu est lisible par le script (double soumission), mais jamais envoyé
            // par un site tiers (ZAP, 2026-11-24).
            String jeton = http.exchange("/api/session", HttpMethod.GET, new HttpEntity<>(new HttpHeaders()),
                            String.class)
                    .getHeaders().getOrDefault(HttpHeaders.SET_COOKIE, List.of()).stream()
                    .filter(valeur -> valeur.startsWith("XSRF-TOKEN=")).findFirst().orElseThrow();
            assertThat(jeton).contains("SameSite=Lax").doesNotContain("HttpOnly");

            Session session = session(inf);
            assertThat(lire(session, "/api/session").getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(http.exchange("/api/session", HttpMethod.DELETE, new HttpEntity<>(session.entetes()),
                    String.class).getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(lire(session, "/api/session").getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        @Test
        @DisplayName("PT-A08 : une écriture sans jeton anti-rejeu est refusée, même avec une session valide")
        void antiRejeu() throws Exception {
            Session session = session(compte(nouvelEtablissement(), "inf", Role.ROLE_TS_INTERVENANT));
            HttpHeaders sansJeton = new HttpHeaders();
            sansJeton.add(HttpHeaders.COOKIE, session.temoins());
            assertThat(http.exchange("/api/session", HttpMethod.DELETE, new HttpEntity<>(sansJeton), String.class)
                    .getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }
    }

    @Nested
    @DisplayName("B. Autorisation et cloisonnement")
    class Autorisation {

        @Test
        @DisplayName("PT-B01 : le dossier d'un usager d'un autre établissement ne se lit pas par son identifiant")
        void idorEntreEtablissements() throws Exception {
            IdentifiantUsager voisin = usagerDe(nouvelEtablissement(), "Etrangere");
            Session session = session(compte(nouvelEtablissement(), "inf", Role.ROLE_TS_INTERVENANT,
                    Role.ROLE_TS_INSCRIPTION));
            ResponseEntity<String> reponse = lire(session, "/api/registre-usagers/" + voisin.valeur());
            assertThat(reponse.getStatusCode().value()).isIn(403, 404);
            assertThat(reponse.getBody()).doesNotContain("Etrangere");
        }

        @Test
        @DisplayName("PT-B02, PT-B03, PT-B05 : élévation verticale refusée — intervenant, administrateur, partenaire")
        void elevation() throws Exception {
            IdentifiantEtablissement ici = nouvelEtablissement();
            Session intervenant = session(compte(ici, "inf", Role.ROLE_TS_INTERVENANT));
            Session administrateur = session(compte(ici, "adm", Role.ROLE_TS_ADMINISTRATION));
            Session partenaire = session(compte(ici, "par", Role.ROLE_TS_PARTENAIRE));
            assertThat(lire(intervenant, "/api/administration/roles").getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(lire(administrateur, "/api/exploitation/etablissements").getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(lire(partenaire, "/api/registre-usagers").getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        }

        @Test
        @DisplayName("PT-B08 : un refus d'accès est inscrit au journal de l'établissement")
        void refusJournalise() throws Exception {
            IdentifiantEtablissement ici = nouvelEtablissement();
            String partenaire = compte(ici, "par", Role.ROLE_TS_PARTENAIRE);
            lire(session(partenaire), "/api/registre-usagers");
            assertThat(jdbc.queryForObject("select count(*) from journal_utilisation where etablissement = ? "
                    + "and auteur = ? and not reussi", Integer.class, ici.code(), partenaire)).isPositive();
        }
    }

    @Nested
    @DisplayName("C. Injection")
    class Injection {

        @Test
        @DisplayName("PT-C01 : injection SQL dans la recherche — aucune ligne étrangère, aucune erreur, table intacte")
        void injectionSql() throws Exception {
            IdentifiantEtablissement ici = nouvelEtablissement();
            usagerDe(nouvelEtablissement(), "Etrangere");
            Session session = session(compte(ici, "ins", Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT));
            int avant = jdbc.queryForObject("select count(*) from usager", Integer.class);
            for (String charge : List.of("' OR '1'='1", "x'; drop table usager; --", "%' union select null--",
                    "\\'; select pg_sleep(5);--")) {
                ResponseEntity<String> reponse = http.exchange("/api/registre-usagers?terme={terme}", HttpMethod.GET,
                        new HttpEntity<>(session.entetes()), String.class, charge);
                assertThat(reponse.getStatusCode().value()).as(charge).isLessThan(500);
                assertThat(reponse.getBody()).as(charge).doesNotContain("Etrangere").doesNotContainIgnoringCase("sql");
            }
            assertThat(jdbc.queryForObject("select count(*) from usager", Integer.class)).isEqualTo(avant);
        }

        @Test
        @DisplayName("PT-C02 et PT-D01 : un identifiant mal formé rend une erreur propre, sans pile ni requête")
        void identifiantMalForme() throws Exception {
            Session session = session(compte(nouvelEtablissement(), "inf", Role.ROLE_TS_INTERVENANT,
                    Role.ROLE_TS_INSCRIPTION));
            ResponseEntity<String> reponse = lire(session, "/api/registre-usagers/1' or '1'='1");
            assertThat(reponse.getStatusCode().value()).isIn(400, 404);
            assertThat(reponse.getBody()).doesNotContain("Exception").doesNotContain("at ca.vinaitsolution")
                    .doesNotContainIgnoringCase("select ");
        }

        @Test
        @DisplayName("PT-C07 : un corps JSON malformé est refusé proprement")
        void jsonMalForme() throws Exception {
            Session session = session(compte(nouvelEtablissement(), "ins", Role.ROLE_TS_INSCRIPTION));
            ResponseEntity<String> reponse = http.exchange("/api/registre-usagers", HttpMethod.POST,
                    new HttpEntity<>("{\"nam\": ", session.entetes()), String.class);
            assertThat(reponse.getStatusCode().value()).isEqualTo(400);
            assertThat(reponse.getBody()).doesNotContain("at com.fasterxml");
        }
    }

    @Nested
    @DisplayName("D. Exposition et configuration")
    class Configuration {

        @Test
        @DisplayName("PT-D02 : en-têtes de sécurité des réponses")
        void entetesDeSecurite() throws Exception {
            Session session = session(compte(nouvelEtablissement(), "inf", Role.ROLE_TS_INTERVENANT));
            HttpHeaders entetes = lire(session, "/api/session").getHeaders();
            assertThat(entetes.getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
            assertThat(entetes.getFirst("X-Frame-Options")).isEqualTo("DENY");
            assertThat(entetes.getFirst("Referrer-Policy")).isEqualTo("strict-origin-when-cross-origin");
            assertThat(entetes.getCacheControl()).contains("no-store");
        }

        @Test
        @DisplayName("PT-D03 : seule la santé de l'actionneur est publique")
        void actionneur() {
            assertThat(lire(null, "/actuator/health").getStatusCode().value()).isLessThan(500);
            for (String adresse : List.of("/actuator/env", "/actuator/beans", "/actuator/configprops",
                    "/actuator/heapdump", "/actuator/prometheus")) {
                assertThat(lire(null, adresse).getStatusCode().value()).as(adresse).isIn(401, 403, 404);
            }
        }

        @Test
        @DisplayName("PT-D04 : une origine étrangère n'obtient aucune autorisation CORS")
        void cors() throws Exception {
            Session session = session(compte(nouvelEtablissement(), "inf", Role.ROLE_TS_INTERVENANT));
            HttpHeaders entetes = session.entetes();
            entetes.setOrigin("https://attaquant.example");
            ResponseEntity<String> reponse = http.exchange("/api/session", HttpMethod.GET, new HttpEntity<>(entetes),
                    String.class);
            assertThat(reponse.getHeaders().getAccessControlAllowOrigin()).isNull();
        }

        @Test
        @DisplayName("PT-D05 : une page démesurée est bornée ou refusée")
        void paginationBornee() throws Exception {
            Session session = session(compte(nouvelEtablissement(), "ins", Role.ROLE_TS_INSCRIPTION,
                    Role.ROLE_TS_INTERVENANT));
            ResponseEntity<String> reponse = lire(session, "/api/registre-usagers?taille=100000");
            if (reponse.getStatusCode().is2xxSuccessful()) {
                JsonNode page = JSON.readTree(reponse.getBody());
                assertThat(page.path("taille").asInt(page.path("size").asInt(0))).isLessThanOrEqualTo(1000);
            } else {
                assertThat(reponse.getStatusCode().value()).as("refus du client, non une panne").isIn(400, 422);
            }
        }
    }
}
