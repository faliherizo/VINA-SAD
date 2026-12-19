package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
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
import org.springframework.http.ResponseEntity;
import org.springframework.test.context.ActiveProfiles;

/**
 * Codes de refus vérifiés sur un <strong>serveur réel</strong>, et non sur un MockMvc.
 *
 * <p>Cette distinction n'est pas une coquetterie : elle a révélé un défaut que toute la suite
 * existante laissait passer. Après un refus d'autorisation, Tomcat réexpédie la requête vers
 * {@code /error} ; sur cette nouvelle répartition, le filtre d'identité ne rejoue pas, la requête
 * redevient anonyme, et le 401 de {@code /error} écrasait le 403 légitime. Tout refus de droits se
 * présentait donc au client comme un défaut d'authentification — invitant l'intervenant à se
 * reconnecter alors que le problème était qu'il n'avait pas la permission.
 *
 * <p>MockMvc n'exécute pas cette réexpédition : seul un conteneur de servlets réel la produit. D'où
 * ce test, qui interroge l'application par le réseau.
 *
 * <p>La distinction 401 / 403 compte pour l'exploitation : un 401 fait boucler un client sur sa
 * reconnexion, un 403 lui dit d'arrêter et de demander un droit.
 */
// Base isolée : ce test ouvre un SECOND contexte applicatif (serveur réel, là où les autres
// tests utilisent MockMvc). Deux contextes partageant la même base H2 nommée rejoueraient
// Liquibase sur un schéma déjà initialisé, et le second démarrage échouerait.
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-refus;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Codes de refus sur serveur réel")
class CodesDeRefusSurServeurReelTest {

    @Autowired
    private TestRestTemplate client;

    private ResponseEntity<String> appeler(String chemin, String utilisateur, String roles) {
        HttpHeaders entetes = new HttpHeaders();
        if (utilisateur != null) {
            entetes.set("X-Telesoin-Utilisateur", utilisateur);
            entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        }
        if (roles != null) {
            entetes.set("X-Telesoin-Roles", roles);
        }
        return client.exchange(chemin, HttpMethod.GET, new HttpEntity<>(entetes), String.class);
    }

    @Test
    @DisplayName("un utilisateur identifié mais sans le rôle requis reçoit 403, jamais 401")
    void identifieSansRole() {
        ResponseEntity<String> reponse =
                appeler("/api/tableau-bord/alertes", "magasinier", "ROLE_TS_PARC");

        assertThat(reponse.getStatusCode())
                .as("un refus de droits doit se distinguer d'un défaut d'authentification")
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("une requête sans identité reçoit 401")
    void sansIdentite() {
        assertThat(appeler("/api/tableau-bord/alertes", null, null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("un utilisateur habilité est servi")
    void habilite() {
        assertThat(appeler("/api/tableau-bord/alertes", "inf.tremblay", "ROLE_TS_INTERVENANT")
                .getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }

    @Test
    @DisplayName("un rôle inconnu n'accorde rien et reste un refus de droits")
    void roleInconnu() {
        assertThat(appeler("/api/tableau-bord/alertes", "curieux", "ROLE_INEXISTANT").getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("l'espace usager refuse un intervenant d'un autre établissement sur un usager inconnu")
    void espaceUsagerInconnu() {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", "inf.tremblay");
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", "ROLE_TS_INTERVENANT");

        ResponseEntity<String> reponse = client.exchange(
                "/api/espace-usager/99999999-9999-4999-8999-999999999999", HttpMethod.GET,
                new HttpEntity<>(entetes), String.class);

        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("les sondes de disponibilité restent ouvertes")
    void sondesOuvertes() {
        assertThat(appeler("/actuator/health/readiness", null, null).getStatusCode())
                .isEqualTo(HttpStatus.OK);
    }
    @Test
    @DisplayName("une identité d'en-têtes ne se dépose pas en session : le témoin renvoyé ne fait pas refuser la suite")
    void identiteDEntetesSansSession() {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", "inf.essai-de-charge");
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", "ROLE_TS_INTERVENANT");
        ResponseEntity<String> premiere = client.exchange("/api/tableau-bord/alertes", HttpMethod.GET,
                new HttpEntity<>(entetes), String.class);
        java.util.List<String> temoins = premiere.getHeaders().getOrDefault(HttpHeaders.SET_COOKIE, java.util.List.of());
        temoins.forEach(temoin -> entetes.add(HttpHeaders.COOKIE, temoin.split(";", 2)[0]));

        ResponseEntity<String> seconde = client.exchange("/api/tableau-bord/alertes", HttpMethod.GET,
                new HttpEntity<>(entetes), String.class);

        assertThat(premiere.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(temoins).as("aucune session ouverte pour une identité d'en-têtes")
                .noneMatch(temoin -> temoin.startsWith("JSESSIONID="));
        assertThat(seconde.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
