package ca.vinaitsolution.telesoin.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi;
import ca.vinaitsolution.telesoin.domain.partenaire.CourrierDesPartenaires;
import ca.vinaitsolution.telesoin.domain.travaux.CourrierDesTravaux;
import ca.vinaitsolution.telesoin.domain.usager.MessagerieDesInvitations;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.communication.BoiteDEssai;
import ca.vinaitsolution.telesoin.infrastructure.communication.ContratDeLaMessagerieDesInvitations;
import ca.vinaitsolution.telesoin.infrastructure.communication.ContratDeLaPasserelleDEnvoi;
import ca.vinaitsolution.telesoin.infrastructure.communication.ContratDuCourrierDesPartenaires;
import ca.vinaitsolution.telesoin.infrastructure.communication.CourrierDesPartenairesSmtp;
import ca.vinaitsolution.telesoin.infrastructure.communication.MessagerieDesInvitationsParCourriel;
import ca.vinaitsolution.telesoin.infrastructure.communication.MessagerieDesInvitationsParTextoSimule;
import ca.vinaitsolution.telesoin.infrastructure.communication.PasserelleCourrielSmtp;
import ca.vinaitsolution.telesoin.infrastructure.travaux.ContratDuCourrierDesTravaux;
import ca.vinaitsolution.telesoin.infrastructure.travaux.CourrierDesTravauxSmtp;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * US-651 — les contrats des ports de courriel joués contre Mailpit, la boîte de la démonstration OVH
 * ({@code docker-compose.courriel.yml}, ADR-0265), dans l'image qu'elle épingle. Chaque adaptateur SMTP de production y
 * remet réellement par SMTP; ce qui arrive est relu par l'API de Mailpit. Les mêmes contrats se jouent contre le relais
 * d'essai en mémoire dans l'infrastructure : c'est ce qui prouve que la doublure de démonstration et l'essai unitaire
 * voient le même comportement.
 */
@EssaiDIntegration
@EnabledIf("dockerDisponible")
@DisplayName("Adaptateurs SMTP sur Mailpit, la boîte de démonstration — contrats des ports (US-651)")
class RelaisSmtpSurMailpitContratTest {

    private static final String IMAGE = "axllent/mailpit:v1.34.1";
    private static final String EXPEDITEUR = "telesoin@demonstration.invalid";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();
    @SuppressWarnings("resource")
    private static final GenericContainer<?> MAILPIT = new GenericContainer<>(DockerImageName.parse(IMAGE))
            .withExposedPorts(1025, 8025)
            .waitingFor(Wait.forHttp("/readyz").forPort(8025));

    static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    @BeforeAll
    static void demarrer() {
        MAILPIT.start();
    }

    @AfterAll
    static void arreter() {
        MAILPIT.stop();
    }

    private final BoiteMailpit boite = new BoiteMailpit();

    @BeforeEach
    void viderLaBoite() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<Void> reponse = client.send(HttpRequest.newBuilder(adresse("/api/v1/messages")).DELETE()
                    .build(), HttpResponse.BodyHandlers.discarding());
            assertThat(reponse.statusCode()).isEqualTo(200);
        }
    }

    private static URI adresse(String chemin) {
        return URI.create("http://" + MAILPIT.getHost() + ":" + MAILPIT.getMappedPort(8025) + chemin);
    }

    /** Mailpit vu comme un relais d'essai : la panne pointe le relais vers un port fermé. */
    private static final class BoiteMailpit implements BoiteDEssai {

        private boolean enPanne;

        @Override
        public JavaMailSender relais() {
            JavaMailSenderImpl relais = new JavaMailSenderImpl();
            relais.setHost(MAILPIT.getHost());
            relais.setPort(enPanne ? 1 : MAILPIT.getMappedPort(1025));
            relais.getJavaMailProperties().put("mail.smtp.connectiontimeout", "5000");
            relais.getJavaMailProperties().put("mail.smtp.timeout", "5000");
            return relais;
        }

        @Override
        public void tomberEnPanne() {
            enPanne = true;
        }

        @Override
        public List<String> textes() {
            List<String> textes = new ArrayList<>();
            for (JsonNode message : messages()) {
                JsonNode complet = lire("/api/v1/message/" + message.get("ID").asString());
                textes.add(complet.get("Subject").asString() + "\n" + complet.get("Text").asString());
            }
            return textes;
        }

        @Override
        public List<String> destinataires() {
            List<String> destinataires = new ArrayList<>();
            messages().forEach(message -> message.get("To")
                    .forEach(destinataire -> destinataires.add(destinataire.get("Address").asString())));
            return destinataires;
        }

        /** Les messages arrivés, du plus ancien au plus récent (Mailpit les rend du plus récent au plus ancien). */
        private static List<JsonNode> messages() {
            List<JsonNode> messages = new ArrayList<>();
            lire("/api/v1/messages").get("messages").forEach(message -> messages.addFirst(message));
            return messages;
        }

        private static JsonNode lire(String chemin) {
            try (HttpClient client = HttpClient.newHttpClient()) {
                HttpResponse<String> reponse = client.send(HttpRequest.newBuilder(adresse(chemin)).GET().build(),
                        HttpResponse.BodyHandlers.ofString());
                assertThat(reponse.statusCode()).isEqualTo(200);
                return JSON.readTree(reponse.body());
            } catch (IOException illisible) {
                throw new UncheckedIOException(illisible);
            } catch (InterruptedException interrompu) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException(interrompu);
            }
        }
    }

    @Nested
    @DisplayName("passerelle des notifications")
    class Notifications extends ContratDeLaPasserelleDEnvoi {

        @Override
        protected PasserelleDEnvoi passerelle() {
            return new PasserelleCourrielSmtp(boite.relais(), EXPEDITEUR);
        }

        @Override
        protected PasserelleDEnvoi passerelleNonConfiguree() {
            return new PasserelleCourrielSmtp(null, EXPEDITEUR);
        }

        @Override
        protected String destinataire() {
            return "louise.tremblay@exemple.invalid";
        }

        @Override
        protected void tomberEnPanne() {
            boite.tomberEnPanne();
        }

        @Override
        protected List<String> remis() {
            return boite.textes();
        }

        @Override
        protected List<String> destinataires() {
            return boite.destinataires();
        }
    }

    @Nested
    @DisplayName("courrier des partenaires")
    class Partenaires extends ContratDuCourrierDesPartenaires {

        @Override
        protected CourrierDesPartenaires courrier() {
            return new CourrierDesPartenairesSmtp(boite.relais(), EXPEDITEUR);
        }

        @Override
        protected CourrierDesPartenaires courrierNonConfigure() {
            return new CourrierDesPartenairesSmtp(boite.relais(), " ");
        }

        @Override
        protected void tomberEnPanne() {
            boite.tomberEnPanne();
        }

        @Override
        protected List<String> remis() {
            return boite.textes();
        }

        @Override
        protected List<String> destinataires() {
            return boite.destinataires();
        }
    }

    @Nested
    @DisplayName("avis de travaux")
    class Travaux extends ContratDuCourrierDesTravaux {

        @Override
        protected CourrierDesTravaux courrier() {
            return new CourrierDesTravauxSmtp(boite.relais(), EXPEDITEUR, ZoneId.of("America/Toronto"));
        }

        @Override
        protected CourrierDesTravaux courrierNonConfigure() {
            return new CourrierDesTravauxSmtp(null, EXPEDITEUR, ZoneId.of("America/Toronto"));
        }

        @Override
        protected void tomberEnPanne() {
            boite.tomberEnPanne();
        }

        @Override
        protected List<String> remis() {
            return boite.textes();
        }

        @Override
        protected List<String> destinataires() {
            return boite.destinataires();
        }
    }

    /** Une messagerie des invitations sur Mailpit : la panne rebâtit la messagerie sur le relais fermé. */
    abstract class SurMailpit implements ContratDeLaMessagerieDesInvitations {

        abstract MessagerieDesInvitations sur(JavaMailSender relais);

        @Override
        public MessagerieDesInvitations messagerie() {
            return sur(boite.relais());
        }

        @Override
        public boolean configuree() {
            return true;
        }

        @Override
        public void tomberEnPanne() {
            boite.tomberEnPanne();
        }

        @Override
        public List<String> remis() {
            return boite.textes();
        }
    }

    @Nested
    @DisplayName("invitation par courriel")
    class InvitationParCourriel extends SurMailpit {

        @Override
        MessagerieDesInvitations sur(JavaMailSender relais) {
            return new MessagerieDesInvitationsParCourriel(relais, EXPEDITEUR);
        }
    }

    @Nested
    @DisplayName("invitation par texto simulé")
    class InvitationParTextoSimule extends SurMailpit {

        @Override
        MessagerieDesInvitations sur(JavaMailSender relais) {
            return new MessagerieDesInvitationsParTextoSimule(relais, EXPEDITEUR);
        }
    }
}
