package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.PasserelleDeSonnerie;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.SignalDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.PasserelleDeSonnerieSimulee;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;

/**
 * US-634 (ADR-0251) — la sonnerie par notification poussée, de bout en bout par HTTP : le téléphone de l'usager
 * s'inscrit, l'infirmière appelle, la voie (bac à sable du profil de développement) reçoit « sonner »; l'usager refuse,
 * elle reçoit « taire »; l'équipe ne peut pas inscrire d'appareil; le retrait à la déconnexion fait cesser la sonnerie.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-sonnerie;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Sonnerie des appels par HTTP (US-634)")
class SonnerieDesAppelsHttpTest {

    private static final String USAGER = "11111111-1111-4111-8111-111111111111";
    private static final String JETON = "essai-http:" + "s".repeat(40);

    @Autowired
    private TestRestTemplate http;

    @Autowired
    private List<PasserelleDeSonnerie> passerellesDeSonnerie;

    private HttpHeaders entetes(String utilisateur, String roles) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", utilisateur);
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", roles);
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    private int statut(HttpMethod methode, String chemin, HttpHeaders entetes, String corps) {
        return http.exchange(chemin, methode, new HttpEntity<>(corps, entetes), String.class).getStatusCode().value();
    }

    private PasserelleDeSonnerieSimulee fcm() {
        return passerellesDeSonnerie.stream().filter(passerelle -> passerelle.voie() == VoieDeSonnerie.FCM)
                .map(PasserelleDeSonnerieSimulee.class::cast).findFirst().orElseThrow();
    }

    private String nature() {
        for (Object valeur : http.exchange("/api/referentiels/nature-d-appel", HttpMethod.GET,
                new HttpEntity<>(entetes("inf.tremblay", "ROLE_TS_INTERVENANT")), List.class).getBody()) {
            if ("SUIVI_PROGRAMME".equals(((Map<?, ?>) valeur).get("code"))) {
                return String.valueOf(((Map<?, ?>) valeur).get("id"));
            }
        }
        throw new AssertionError("Nature SUIVI_PROGRAMME absente.");
    }

    private String appeler(String nature) {
        Map<?, ?> acces = http.exchange("/api/appels", HttpMethod.POST, new HttpEntity<>(
                "{\"usager\":\"%s\",\"nature\":\"%s\",\"avecVideo\":true}".formatted(USAGER, nature),
                entetes("inf.tremblay", "ROLE_TS_INTERVENANT")), Map.class).getBody();
        return String.valueOf(((Map<?, ?>) acces.get("appel")).get("identifiant"));
    }

    /** Attend, au plus dix secondes, la poussée de ce geste pour cet appel : la sonnerie part hors de la requête. */
    private boolean poussee(String appel, SignalDeSonnerie.Geste geste) throws InterruptedException {
        Instant limite = Instant.now().plus(Duration.ofSeconds(10));
        while (Instant.now().isBefore(limite)) {
            if (fcm().poussees().stream().anyMatch(poussee -> poussee.signal().appel().equals(UUID.fromString(appel))
                    && poussee.signal().geste() == geste && poussee.jeton().valeur().equals(JETON))) {
                return true;
            }
            Thread.sleep(100);
        }
        return false;
    }

    @Test
    @DisplayName("inscrit, le téléphone sonne à l'appel et se tait au refus; retiré, il ne sonne plus")
    void sonnerDeBoutEnBout() throws Exception {
        String inscription = "{\"usager\":\"%s\",\"jeton\":\"%s\",\"voie\":\"FCM\"}".formatted(USAGER, JETON);
        assertThat(statut(HttpMethod.PUT, "/api/appels/appareils-de-sonnerie",
                entetes("inf.tremblay", "ROLE_TS_INTERVENANT"), inscription)).as("l'équipe n'inscrit pas").isEqualTo(403);
        assertThat(statut(HttpMethod.PUT, "/api/appels/appareils-de-sonnerie", entetes(USAGER, "ROLE_TS_USAGER"),
                "{\"usager\":\"%s\",\"jeton\":\"court\",\"voie\":\"FCM\"}".formatted(USAGER))).isEqualTo(422);
        assertThat(statut(HttpMethod.PUT, "/api/appels/appareils-de-sonnerie", entetes(USAGER, "ROLE_TS_USAGER"),
                "{\"jeton\":\"%s\"}".formatted(JETON))).as("dossier manquant").isEqualTo(400);
        assertThat(statut(HttpMethod.PUT, "/api/appels/appareils-de-sonnerie", entetes(USAGER, "ROLE_TS_USAGER"),
                inscription)).isEqualTo(204);

        String nature = nature();
        String appel = appeler(nature);
        assertThat(poussee(appel, SignalDeSonnerie.Geste.SONNER)).as("sonner").isTrue();

        assertThat(statut(HttpMethod.POST, "/api/appels/%s/refus".formatted(appel), entetes(USAGER, "ROLE_TS_USAGER"),
                "")).isEqualTo(204);
        assertThat(poussee(appel, SignalDeSonnerie.Geste.TAIRE)).as("taire").isTrue();

        assertThat(statut(HttpMethod.POST, "/api/appels/appareils-de-sonnerie/retrait",
                entetes(USAGER, "ROLE_TS_USAGER"), "{\"jeton\":\"%s\"}".formatted(JETON))).isEqualTo(204);
        String suivant = appeler(nature);
        assertThat(poussee(suivant, SignalDeSonnerie.Geste.SONNER)).as("retiré : plus de sonnerie").isFalse();
    }
}
