package ca.vinaitsolution.telesoin.infrastructure.notification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.CanalDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import ca.vinaitsolution.telesoin.domain.notification.PasserelleDesRecus;
import ca.vinaitsolution.telesoin.domain.notification.RecuAttendu;
import ca.vinaitsolution.telesoin.domain.notification.ResultatDeLivraison;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * Preuve d'acceptation de VINA Poussée (document 16, C1) : le canal mobile de Télésoin, tel qu'il part en
 * production ({@link CanalExpoPush}), contre l'image du produit en mode banc — aucun envoi vers Apple ni Google. Les
 * deux contrats de port qui tiennent le simulateur interne tiennent aussi contre le produit (LSP) : celui du canal,
 * et celui de la passerelle des reçus. Le banc rend les requêtes reçues, qui servent à vérifier la minimisation.
 *
 * <p>L'image se construit dans ~/project/vina-poussee ({@code docker build -t vina-poussee:0.1.0 .}); absente (CI),
 * l'essai ne s'exécute pas.
 */
@EssaiDIntegration
@EnabledIf("imageDisponible")
@DisplayName("Canal mobile : Télésoin livre par VINA Poussée réel (contrat public send / getReceipts)")
class CanalExpoPushSurVinaPousseeTest extends ContratDuCanalDeNotification {

    static final String IMAGE = "vina-poussee:0.1.0";
    private static final String JETON_DE_CONTROLE = "controle-" + UUID.randomUUID();
    private static final String IPHONE = "ExponentPushToken[iphone-de-inf-a]";
    /* Port local fermé : la passerelle « tombée », sans arrêter le conteneur partagé. */
    private static final URI INJOIGNABLE = URI.create("http://127.0.0.1:9");
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    @SuppressWarnings("resource")
    private static final GenericContainer<?> POUSSEE = new GenericContainer<>(DockerImageName.parse(IMAGE))
            .withExposedPorts(8080)
            .withEnv("SPRING_PROFILES_ACTIVE", "banc")
            .withEnv("VINA_POUSSEE_BANC_JETON", JETON_DE_CONTROLE)
            .waitingFor(Wait.forHttp("/actuator/health").forPort(8080).forStatusCode(200)
                    .withStartupTimeout(Duration.ofMinutes(3)));

    private final NotificationsEnMemoire.Jetons jetons = new NotificationsEnMemoire.Jetons();

    static boolean imageDisponible() {
        if (!DockerClientFactory.instance().isDockerAvailable()) {
            return false;
        }
        try {
            DockerClientFactory.instance().client().inspectImageCmd(IMAGE).exec();
            return true;
        } catch (RuntimeException absente) {
            return false;
        }
    }

    @BeforeAll
    static void demarrer() {
        POUSSEE.start();
    }

    @AfterAll
    static void arreter() {
        POUSSEE.stop();
    }

    @BeforeEach
    void remettreLeBancAZero() throws IOException, InterruptedException {
        HttpResponse<Void> reponse = CLIENT.send(controle("/banc").DELETE().build(),
                HttpResponse.BodyHandlers.discarding());
        assertThat(reponse.statusCode()).isEqualTo(204);
    }

    private static URI adresse() {
        return URI.create("http://" + POUSSEE.getHost() + ":" + POUSSEE.getMappedPort(8080));
    }

    private static HttpRequest.Builder controle(String chemin) {
        return HttpRequest.newBuilder(adresse().resolve(chemin)).timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + JETON_DE_CONTROLE);
    }

    private CanalExpoPush canalVers(URI adresse) {
        return new CanalExpoPush(adresse, Optional.empty(), CLIENT, jetons);
    }

    private void enregistrer(String destinataire, String jeton) {
        jetons.enregistrer(new JetonDAppareil(ICI, destinataire, jeton, JetonDAppareil.Plateforme.IOS,
                Instant.EPOCH));
    }

    @Override
    protected CanalDeNotification canal() {
        enregistrer(DESTINATAIRE, IPHONE);
        return canalVers(adresse());
    }

    @Override
    protected CanalDeNotification canalEnPanne() {
        enregistrer(DESTINATAIRE, IPHONE);
        return canalVers(INJOIGNABLE);
    }

    @Override
    protected Canal canalAttendu() {
        return Canal.MOBILE;
    }

    @Override
    protected boolean laisseDesRecus() {
        return true;
    }

    @Override
    protected List<String> transmis() {
        try {
            HttpResponse<String> reponse = CLIENT.send(controle("/banc/requetes").GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(reponse.statusCode()).isEqualTo(200);
            List<String> corps = new ArrayList<>();
            for (JsonNode requete : JSON.readTree(reponse.body())) {
                if (requete.path("chemin").asString().endsWith(CanalExpoPush.CHEMIN)) {
                    corps.add(requete.path("corps").asString());
                }
            }
            return corps;
        } catch (IOException echec) {
            throw new IllegalStateException("Requêtes du banc illisibles.", echec);
        } catch (InterruptedException interrompu) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Lecture du banc interrompue.", interrompu);
        }
    }

    @Test
    @DisplayName("un appareil désinstallé à l'envoi (règle « Perime » du banc) : jeton retiré, l'autre appareil livré")
    void jetonPerimeRetire() {
        enregistrer(DESTINATAIRE, IPHONE);
        enregistrer(DESTINATAIRE, "ExponentPushToken[Perime]");

        ResultatDeLivraison resultat = canalVers(adresse()).livrer(notification(SujetDeNotification.TOURNEE_MODIFIEE,
                Canal.MOBILE));

        assertThat(resultat).isInstanceOf(ResultatDeLivraison.Livree.class);
        assertThat(resultat.detail()).contains("1 jeton(s) périmé(s) retiré(s)");
        assertThat(jetons.deLUtilisateur(ICI, DESTINATAIRE)).extracting(JetonDAppareil::jeton).containsExactly(IPHONE);
    }

    /** Les reçus relus auprès du produit : remis, appareil disparu (règle « Desinstalle »), ticket inconnu. */
    @Nested
    @DisplayName("Passerelle des reçus sur VINA Poussée réel")
    class Recus extends ContratDeLaPasserelleDesRecus {

        /** Livre une notification à l'appareil de ce jeton et rend le ticket accepté. */
        private String accepter(String jeton) {
            String destinataire = "inf." + UUID.randomUUID();
            enregistrer(destinataire, jeton);
            ResultatDeLivraison resultat = canalVers(adresse()).livrer(new NotificationPoussee(UUID.randomUUID(), ICI,
                    destinataire, SujetDeNotification.TOURNEE_MODIFIEE, Canal.MOBILE, "cle:" + destinataire,
                    Instant.EPOCH));
            return ((ResultatDeLivraison.Livree) resultat).recus().stream().map(RecuAttendu::ticket).findFirst()
                    .orElseThrow();
        }

        @Override
        protected PasserelleDesRecus passerelle() {
            return canalVers(adresse());
        }

        @Override
        protected PasserelleDesRecus passerelleEnPanne() {
            return canalVers(INJOIGNABLE);
        }

        @Override
        protected String ticketRemis() {
            return accepter("ExponentPushToken[remis]");
        }

        @Override
        protected String ticketDUnAppareilDisparu() {
            return accepter("ExponentPushToken[Desinstalle]");
        }
    }
}
