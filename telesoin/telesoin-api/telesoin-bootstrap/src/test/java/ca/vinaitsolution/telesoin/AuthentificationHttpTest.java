package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.util.List;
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
import org.springframework.test.context.ActiveProfiles;

/**
 * Authentification par mot de passe, de bout en bout.
 *
 * <p>Elle ferme une porte qui était grande ouverte : l'identité — et surtout l'établissement —
 * voyageait dans des en-têtes que n'importe quel appelant pouvait écrire. Le cloisonnement était
 * donc rigoureux en base et sans effet à l'entrée : il suffisait de se déclarer d'un autre
 * établissement pour lire ses dossiers.
 *
 * <p>Ce que ces essais établissent, et qu'aucun essai de cas d'utilisation ne peut atteindre :
 * la session vit côté serveur, le témoin est {@code HttpOnly}, l'établissement vient du compte, et
 * un compte se verrouille avant qu'un mot de passe ne se devine.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "spring.datasource.url=jdbc:h2:mem:telesoin-auth;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;"
                        + "DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH",
                // Les en-têtes sont éteints ici : c'est la configuration de production que ces
                // essais éprouvent, et ils ne prouveraient rien s'ils pouvaient s'en passer.
                "telesoin.securite.entetes-de-developpement=false"})
@ActiveProfiles("dev")
@DisplayName("Authentification")
class AuthentificationHttpTest {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    private static final String MOT_DE_PASSE = "Telesoin2026!";

    @Autowired
    private TestRestTemplate client;

    private ResponseEntity<String> ouvrir(String identifiant, String motDePasse) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return client.exchange("/api/session", HttpMethod.POST,
                new HttpEntity<>("""
                        {"identifiant":"%s","motDePasse":"%s"}"""
                        .formatted(identifiant, motDePasse), entetes), String.class);
    }

    @Nested
    @DisplayName("Refus d'accès")
    class RefusDAcces {

        private ResponseEntity<String> ecrireSansJeton(String corps) {
            HttpHeaders entetes = new HttpHeaders();
            entetes.setContentType(MediaType.APPLICATION_JSON);
            return client.exchange("/api/demandes", HttpMethod.POST, new HttpEntity<>(corps, entetes), String.class);
        }

        @Test
        @DisplayName("sans jeton anti-rejeu : problème RFC 9457 invariable, quel que soit le corps envoyé")
        void refusInvariable() throws Exception {
            // Deux corps qui ne diffèrent que par une charge d'injection : un refus qui varierait (horodatage)
            // se lirait comme une réponse manipulée par la charge (ZAP 40018, C-2026-010).
            ResponseEntity<String> premier = ecrireSansJeton("{\"service\":\"John Doe AND 1=1 -- \"}");
            ResponseEntity<String> second = ecrireSansJeton("{\"service\":\"John Doe AND 1=2 -- \"}");

            assertThat(premier.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
            assertThat(MediaType.APPLICATION_PROBLEM_JSON.isCompatibleWith(premier.getHeaders().getContentType())).isTrue();
            assertThat(second.getBody()).isEqualTo(premier.getBody());
            JsonNode probleme = JSON.readTree(premier.getBody());
            assertThat(probleme.path("status").asInt()).isEqualTo(403);
            assertThat(probleme.path("title").asString()).isEqualTo("Accès refusé");
            assertThat(probleme.path("instance").asString()).isEqualTo("/api/demandes");
            // Ni horodatage ni détail : le client garde son message traduit.
            assertThat(probleme.has("timestamp")).isFalse();
            assertThat(probleme.has("detail")).isFalse();
        }
    }

    @Nested
    @DisplayName("Ouverture de session")
    class Ouverture {

        @Test
        @DisplayName("rend l'identité et l'établissement du compte, jamais ceux qu'on demande")
        void ouvertureReussie() throws Exception {
            ResponseEntity<String> reponse = ouvrir("inf.tremblay", MOT_DE_PASSE);

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
            JsonNode session = JSON.readTree(reponse.getBody());

            assertThat(session.path("identifiant").asString()).isEqualTo("inf.tremblay");
            assertThat(session.path("etablissement").asString()).isEqualTo("SQ-CN");
            assertThat(session.path("nomEtablissement").asString()).contains("Capitale-Nationale");
            assertThat(session.path("roles")).anySatisfy(role ->
                    assertThat(role.asString()).isEqualTo("ROLE_TS_INTERVENANT"));
        }

        @Test
        @DisplayName("rend les permissions de ses rôles, pour que l'interface n'offre que ce que le serveur acceptera")
        void permissionsRendues() throws Exception {
            ResponseEntity<String> ouverture = ouvrir("inf.tremblay", MOT_DE_PASSE);
            JsonNode session = JSON.readTree(ouverture.getBody());

            List<String> permissions = new java.util.ArrayList<>();
            session.path("permissions").forEach(permission -> permissions.add(permission.asString()));
            assertThat(permissions).contains("dossier-sante.dossier.consigner")
                    .doesNotContain("objets-connectes.parc.gerer")
                    .isSorted();

            // La relecture au démarrage de l'interface rend les mêmes.
            HttpHeaders entetes = new HttpHeaders();
            entetes.put(HttpHeaders.COOKIE, ouverture.getHeaders().get(HttpHeaders.SET_COOKIE).stream()
                    .map(temoin -> temoin.split(";", 2)[0]).toList());
            JsonNode relue = JSON.readTree(client.exchange("/api/session", HttpMethod.GET,
                    new HttpEntity<>(entetes), String.class).getBody());
            assertThat(relue.path("nomEtablissement").asString()).isEqualTo(session.path("nomEtablissement").asString());
            assertThat(relue.path("permissions")).isEqualTo(session.path("permissions"));
        }

        @Test
        @DisplayName("dépose un témoin de session inaccessible au script de la page")
        void temoinHttpOnly() {
            List<String> temoins = ouvrir("inf.tremblay", MOT_DE_PASSE)
                    .getHeaders().get(HttpHeaders.SET_COOKIE);

            assertThat(temoins).isNotNull();
            // « HttpOnly » : ni l'identité, ni les rôles, ni l'établissement ne sont lisibles par
            // un script — c'est précisément ce qui manquait quand ils voyageaient en en-têtes.
            assertThat(temoins).anySatisfy(temoin ->
                    assertThat(temoin).contains("JSESSIONID").containsIgnoringCase("HttpOnly"));
        }

        @Test
        @DisplayName("la session rend le jeton anti-rejeu, sans quoi une application native ne peut qu'écrire… rien")
        void jetonAntiRejeuRendu() throws Exception {
            /*
             * Un navigateur lit le jeton dans un témoin et le renvoie de lui-même ; une application
             * native ne le peut pas — son bocal à témoins appartient à la pile réseau du système,
             * non au code. Sans ce champ, chaque envoi depuis le téléphone est refusé en 403, et
             * l'application du domicile ne sert plus qu'à lire : aucune mesure ne remonte.
             */
            JsonNode session = JSON.readTree(ouvrir("inf.tremblay", MOT_DE_PASSE).getBody());

            assertThat(session.path("jetonAntiRejeu").asString())
                    .as("rendu à l'ouverture, où le client en a besoin dès sa première écriture")
                    .isNotBlank();
        }

        @Test
        @DisplayName("une écriture sans le jeton est refusée ; avec le jeton, elle passe")
        void ecritureExigeLeJeton() throws Exception {
            /*
             * Les deux moitiés comptent. Le refus prouve que la protection anti-rejeu est en place
             * — un site tiers ne peut pas faire agir un usager à son insu. L'acceptation prouve
             * qu'un client légitime qui renvoie le jeton n'est pas bloqué : c'est exactement ce que
             * fait l'application mobile, et rien d'autre ne le vérifiait.
             *
             * La fermeture de session sert de cobaye, délibérément : elle est protégée comme toute
             * écriture, et n'altère que la session de cet essai. Un changement de mot de passe
             * aurait modifié un compte que les essais suivants réutilisent — ils échouaient alors
             * en cascade, pour une raison sans rapport avec ce qu'ils vérifient.
             */
            ResponseEntity<String> ouverture = ouvrir("inf.tremblay", MOT_DE_PASSE);
            String temoins = String.join("; ",
                    ouverture.getHeaders().getOrDefault(HttpHeaders.SET_COOKIE, List.of()));
            String jeton = JSON.readTree(ouverture.getBody()).path("jetonAntiRejeu").asString();

            HttpHeaders sansJeton = new HttpHeaders();
            sansJeton.add(HttpHeaders.COOKIE, temoins);

            assertThat(client.exchange("/api/session", HttpMethod.DELETE,
                    new HttpEntity<>(null, sansJeton), String.class).getStatusCode())
                    .as("sans jeton, l'écriture est refusée")
                    .isEqualTo(HttpStatus.FORBIDDEN);

            HttpHeaders avecJeton = new HttpHeaders();
            avecJeton.add(HttpHeaders.COOKIE, temoins);
            avecJeton.add("X-XSRF-TOKEN", jeton);

            assertThat(client.exchange("/api/session", HttpMethod.DELETE,
                    new HttpEntity<>(null, avecJeton), String.class).getStatusCode())
                    .as("avec le jeton, un client légitime n'est pas bloqué")
                    .isEqualTo(HttpStatus.NO_CONTENT);
        }

        @Test
        @DisplayName("un compte inconnu et un mot de passe faux se répondent de la même façon")
        void memeRefusPourLesDeux() {
            ResponseEntity<String> compteInconnu = ouvrir("personne.inexistante", MOT_DE_PASSE);
            ResponseEntity<String> motDePasseFaux = ouvrir("inf.tremblay", "MauvaisMotDePasse!");

            // Distinguer les deux offrirait la liste des comptes existants à qui essaie.
            assertThat(compteInconnu.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(motDePasseFaux.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
            assertThat(compteInconnu.getBody()).isEqualTo(motDePasseFaux.getBody());
        }

        @Test
        @DisplayName("l'usager se connecte sous un nom lisible, et agit sous l'identité de sa fiche")
        void lUsagerSeConnecte() throws Exception {
            ResponseEntity<String> reponse = ouvrir("louise.tremblay", MOT_DE_PASSE);

            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
            JsonNode session = JSON.readTree(reponse.getBody());

            // Le domaine reconnaît l'usager en comparant l'identifiant de l'appelant à celui de son
            // dossier. Sans cette distinction, il devrait ouvrir sa session en tapant l'UUID.
            assertThat(session.path("identifiant").asString())
                    .isEqualTo("11111111-1111-4111-8111-111111111111");
            assertThat(session.path("nomAffichage").asString()).isEqualTo("Louise Tremblay");
            assertThat(session.path("roles")).singleElement()
                    .satisfies(role -> assertThat(role.asString()).isEqualTo("ROLE_TS_USAGER"));
        }
    }

    @Nested
    @DisplayName("Sans session")
    class SansSession {

        @Test
        @DisplayName("les en-têtes de développement n'authentifient rien")
        void lesEntetesNAuthentifientRien() {
            HttpHeaders entetes = new HttpHeaders();
            entetes.set("X-Telesoin-Utilisateur", "inf.tremblay");
            entetes.set("X-Telesoin-Etablissement", "SQ-AT");
            entetes.set("X-Telesoin-Roles", "ROLE_TS_INTERVENANT,ROLE_TS_PILOTAGE");

            ResponseEntity<String> reponse = client.exchange(
                    "/api/tableau-bord/alertes?page=0&taille=1", HttpMethod.GET,
                    new HttpEntity<>(entetes), String.class);

            // C'est le cœur du cloisonnement : personne ne choisit son établissement.
            assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        }

        @Test
        @DisplayName("une lecture refuse l'accès plutôt que de rendre une liste vide")
        void lectureRefusee() {
            assertThat(client.getForEntity("/api/mon-compte", String.class).getStatusCode())
                    .isEqualTo(HttpStatus.UNAUTHORIZED);
        }
    }
}
