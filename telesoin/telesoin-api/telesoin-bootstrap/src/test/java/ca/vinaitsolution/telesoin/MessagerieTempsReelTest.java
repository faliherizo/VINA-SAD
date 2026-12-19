package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.lang.reflect.Type;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

/**
 * Messagerie instantanée sur une <strong>vraie connexion WebSocket</strong>.
 *
 * <p>Ce test ouvre une connexion par le réseau, s'abonne et publie, exactement comme le navigateur.
 * Il éprouve ce qu'un test de cas d'utilisation ne peut pas atteindre : la poignée de main, la
 * lecture des en-têtes d'identité, la sérialisation, l'aiguillage des destinations.
 *
 * <p>La propriété la plus importante y est vérifiée directement : un message <strong>refusé</strong>
 * ne produit aucune diffusion et revient à son seul auteur. Confondre les deux ferait apparaître
 * aux autres participants un message que le serveur vient de rejeter — un défaut qu'aucune relecture
 * de code ne rattrape, parce qu'il ne se voit qu'à deux clients connectés.
 */
@EssaiDIntegration
@AutoConfigureTestRestTemplate
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url="
                + "jdbc:h2:mem:telesoin-tempsreel;DB_CLOSE_DELAY=-1;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;"
                + "DEFAULT_NULL_ORDERING=HIGH")
@ActiveProfiles("dev")
@DisplayName("Messagerie temps réel")
class MessagerieTempsReelTest {

    private static final String USAGER = "11111111-1111-4111-8111-111111111111";

    @LocalServerPort
    private int port;

    /**
     * Ouvre une session STOMP en portant l'identité de développement sur la requête de poignée de
     * main — là où le filtre d'identité la lit, comme pour toute requête HTTP. La trame « CONNECT »
     * n'en porte plus aucune : elle n'est pas lue (ADR-0022).
     */
    private StompSession ouvrir(String utilisateur, String roles) throws Exception {
        return ouvrir(utilisateur, roles, "SQ-CN");
    }

    private StompSession ouvrir(String utilisateur, String roles, String etablissement) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new MappingJackson2MessageConverter());

        WebSocketHttpHeaders poigneeDeMain = new WebSocketHttpHeaders();
        poigneeDeMain.add("X-Telesoin-Utilisateur", utilisateur);
        poigneeDeMain.add("X-Telesoin-Etablissement", etablissement);
        poigneeDeMain.add("X-Telesoin-Roles", roles);

        return client.connectAsync("ws://localhost:%d/ws/telesoin".formatted(port),
                        poigneeDeMain, new StompHeaders(), new StompSessionHandlerAdapter() { })
                .get(10, TimeUnit.SECONDS);
    }

    /** Abonnement qui rend la première charge reçue, sous forme de dictionnaire. */
    private CompletableFuture<Map<String, Object>> abonner(StompSession session, String destination) {
        CompletableFuture<Map<String, Object>> attendu = new CompletableFuture<>();

        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders entetes) {
                return Map.class;
            }

            @Override
            @SuppressWarnings("unchecked")
            public void handleFrame(StompHeaders entetes, Object charge) {
                attendu.complete((Map<String, Object>) charge);
            }
        });
        return attendu;
    }

    @Autowired
    private SimpUserRegistry abonnes;

    /**
     * Les abonnements partent chacun sur sa propre connexion : rien n'ordonne leur prise en compte par rapport à
     * l'envoi d'une autre session. Sans cette attente, un abonné enregistré après la diffusion ne reçoit rien (vu en
     * intégration continue, 2026-12-10).
     */
    private void attendreLesAbonnements(String destination, int nombre) throws InterruptedException {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (abonnes.findSubscriptions(abonnement -> destination.equals(abonnement.getDestination())).size() < nombre) {
            assertThat(System.nanoTime()).as("%d abonnement(s) à %s attendu(s)", nombre, destination).isLessThan(limite);
            Thread.sleep(20);
        }
    }

    @Test
    @Timeout(30)
    @DisplayName("diffuse un message à tous les participants du fil")
    void diffusion() throws Exception {
        StompSession intervenant = ouvrir("inf.tremblay", "ROLE_TS_INTERVENANT");
        StompSession usager = ouvrir(USAGER, "ROLE_TS_USAGER");

        // L'usager écoute le fil ; c'est lui qui doit voir arriver le message de l'intervenante.
        CompletableFuture<Map<String, Object>> recu =
                abonner(usager, "/topic/usagers/%s/messages".formatted(USAGER));
        attendreLesAbonnements("/topic/usagers/%s/messages".formatted(USAGER), 1);

        intervenant.send("/app/usagers/%s/messages".formatted(USAGER),
                Map.of("contenu", "Bonjour, vos mesures sont bien reçues."));

        Map<String, Object> message = recu.get(10, TimeUnit.SECONDS);

        assertThat(message).containsEntry("contenu", "Bonjour, vos mesures sont bien reçues.");
        assertThat(message).containsEntry("roleAuteur", "INTERVENANT");
        assertThat(message)
                .as("la vue diffusée est celle que rendrait un rechargement de page")
                .containsKeys("identifiant", "auteur", "envoyeA", "lu");

        intervenant.disconnect();
        usager.disconnect();
    }

    @Test
    @Timeout(30)
    @DisplayName("un refus revient à son seul auteur, et ne paraît sur aucun fil")
    void refusIndividuel() throws Exception {
        // Un proche sans consentement : le domaine refusera l'écriture.
        StompSession sansTitre = ouvrir("proche.sans.titre", "ROLE_TS_PROCHE");

        CompletableFuture<Map<String, Object>> refus = abonner(sansTitre, "/user/queue/refus");

        sansTitre.send("/app/usagers/%s/messages".formatted(USAGER),
                Map.of("contenu", "Message qui ne doit jamais paraître"));

        Map<String, Object> recu = refus.get(10, TimeUnit.SECONDS);

        assertThat(recu).containsEntry("refus", true);
        assertThat(recu.get("motif").toString())
                .as("un refus qui se contenterait de dire « interdit » obligerait à deviner")
                .contains("Aucun titre");

        sansTitre.disconnect();
    }

    @Test
    @Timeout(30)
    @DisplayName("un message refusé n'atteint aucun autre participant")
    void refusSansDiffusion() throws Exception {
        StompSession sansTitre = ouvrir("proche.sans.titre", "ROLE_TS_PROCHE");
        StompSession intervenant = ouvrir("inf.tremblay", "ROLE_TS_INTERVENANT");

        CompletableFuture<Map<String, Object>> surLeFil =
                abonner(intervenant, "/topic/usagers/%s/messages".formatted(USAGER));
        attendreLesAbonnements("/topic/usagers/%s/messages".formatted(USAGER), 1);
        CompletableFuture<Map<String, Object>> refus = abonner(sansTitre, "/user/queue/refus");

        sansTitre.send("/app/usagers/%s/messages".formatted(USAGER),
                Map.of("contenu", "Message qui ne doit jamais paraître"));

        // Le refus arrive : le serveur a bien traité la demande.
        refus.get(10, TimeUnit.SECONDS);

        // Et rien n'est parti sur le fil. L'attente est nécessairement temporelle : on éprouve une
        // absence, et une absence ne se signale pas.
        assertThat(surLeFil)
                .as("un message rejeté qui apparaîtrait aux autres serait pire qu'un message perdu")
                .isNotDone();

        sansTitre.disconnect();
        intervenant.disconnect();
    }

    @Test
    @Timeout(30)
    @DisplayName("un rôle inconnu n'accorde rien, comme sur la voie HTTP")
    void roleInconnu() throws Exception {
        StompSession session = ouvrir("inconnu", "ROLE_TS_INEXISTANT,ROLE_TS_PROCHE");

        CompletableFuture<Map<String, Object>> refus = abonner(session, "/user/queue/refus");

        session.send("/app/usagers/%s/messages".formatted(USAGER), Map.of("contenu", "Essai"));

        assertThat(refus.get(10, TimeUnit.SECONDS))
                .as("les deux voies doivent se comporter pareil, sans quoi une même personne "
                        + "aurait des droits différents selon le transport")
                .containsEntry("refus", true);

        session.disconnect();
    }

    @Test
    @Timeout(30)
    @DisplayName("le message enregistré est relisible par la voie HTTP")
    void memePersistanceQueLaVoieHttp() throws Exception {
        StompSession intervenant = ouvrir("inf.tremblay", "ROLE_TS_INTERVENANT");
        CompletableFuture<Map<String, Object>> recu =
                abonner(intervenant, "/topic/usagers/%s/messages".formatted(USAGER));
        attendreLesAbonnements("/topic/usagers/%s/messages".formatted(USAGER), 1);

        intervenant.send("/app/usagers/%s/messages".formatted(USAGER),
                Map.of("contenu", "Message écrit en temps réel"));

        Map<String, Object> message = recu.get(10, TimeUnit.SECONDS);

        assertThat(message.get("identifiant"))
                .as("un message reçu en direct doit exister au dossier, non seulement à l'écran")
                .isNotNull();

        intervenant.disconnect();
    }

    @Test
    @Timeout(30)
    @DisplayName("plusieurs abonnés reçoivent la même diffusion")
    void diffusionAPlusieurs() throws Exception {
        StompSession intervenant = ouvrir("inf.tremblay", "ROLE_TS_INTERVENANT");
        StompSession usager = ouvrir(USAGER, "ROLE_TS_USAGER");
        StompSession proche = ouvrir("proche.demonstration", "ROLE_TS_PROCHE");

        List<CompletableFuture<Map<String, Object>>> attentes = List.of(
                abonner(usager, "/topic/usagers/%s/messages".formatted(USAGER)),
                abonner(proche, "/topic/usagers/%s/messages".formatted(USAGER)));
        attendreLesAbonnements("/topic/usagers/%s/messages".formatted(USAGER), 2);

        intervenant.send("/app/usagers/%s/messages".formatted(USAGER),
                Map.of("contenu", "Message à trois"));

        for (CompletableFuture<Map<String, Object>> attente : attentes) {
            assertThat(attente.get(10, TimeUnit.SECONDS))
                    .containsEntry("contenu", "Message à trois");
        }

        intervenant.disconnect();
        usager.disconnect();
        proche.disconnect();
    }

    @Autowired
    private TestRestTemplate http;

    @Test
    @Timeout(30)
    @DisplayName("en développement aussi, une session ouverte l'emporte sur les en-têtes de la poignée de main")
    void laSessionLEmporteSurLesEntetes() throws Exception {
        HttpHeaders json = new HttpHeaders();
        json.setContentType(MediaType.APPLICATION_JSON);
        String temoin = http.exchange("/api/session", HttpMethod.POST, new HttpEntity<>("""
                        {"identifiant":"inf.tremblay","motDePasse":"Telesoin2026!"}""", json), String.class)
                .getHeaders().get(HttpHeaders.SET_COOKIE).stream()
                .map(valeur -> valeur.split(";", 2)[0])
                .filter(valeur -> valeur.startsWith("JSESSIONID=")).findFirst().orElseThrow();

        // Les en-têtes déclarent un proche sans titre, dont l'écriture serait refusée : si elle passe,
        // signée de l'intervenante, c'est bien la session qui a fait foi.
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new MappingJackson2MessageConverter());
        WebSocketHttpHeaders poigneeDeMain = new WebSocketHttpHeaders();
        poigneeDeMain.add(HttpHeaders.COOKIE, temoin);
        poigneeDeMain.add("X-Telesoin-Utilisateur", "proche.sans.titre");
        poigneeDeMain.add("X-Telesoin-Etablissement", "SQ-CN");
        poigneeDeMain.add("X-Telesoin-Roles", "ROLE_TS_PROCHE");
        StompSession session = client.connectAsync("ws://localhost:%d/ws/telesoin".formatted(port),
                        poigneeDeMain, new StompHeaders(), new StompSessionHandlerAdapter() { })
                .get(10, TimeUnit.SECONDS);

        CompletableFuture<Map<String, Object>> recu =
                abonner(session, "/topic/usagers/%s/messages".formatted(USAGER));
        session.send("/app/usagers/%s/messages".formatted(USAGER), Map.of("contenu", "Écrit sous la session"));

        assertThat(recu.get(10, TimeUnit.SECONDS)).containsEntry("auteur", "inf.tremblay");
        session.disconnect();
    }

    // ------------------------------------------------------------------ US-633 : voie HTTP et signal individuel

    private static final String SIGNAUX = "/user/queue/signaux";

    private HttpHeaders entetes(String utilisateur, String roles) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.set("X-Telesoin-Utilisateur", utilisateur);
        entetes.set("X-Telesoin-Etablissement", "SQ-CN");
        entetes.set("X-Telesoin-Roles", roles);
        entetes.setContentType(MediaType.APPLICATION_JSON);
        return entetes;
    }

    private Map<?, ?> poster(String chemin, HttpHeaders entetes, String corps) {
        return http.exchange(chemin, HttpMethod.POST, new HttpEntity<>(corps, entetes), Map.class).getBody();
    }

    /** Abonnement qui rend chaque charge reçue, dans l'ordre. */
    private java.util.concurrent.BlockingQueue<Map<String, Object>> recevoir(StompSession session, String destination) {
        java.util.concurrent.BlockingQueue<Map<String, Object>> recues = new java.util.concurrent.LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders entetes) {
                return Map.class;
            }

            @Override
            @SuppressWarnings("unchecked")
            public void handleFrame(StompHeaders entetes, Object charge) {
                recues.add((Map<String, Object>) charge);
            }
        });
        return recues;
    }

    private void attendreLesSignaux(int nombre) throws InterruptedException {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (abonnes.findSubscriptions(abonnement -> abonnement.getDestination().endsWith("/queue/signaux")).size()
                < nombre) {
            assertThat(System.nanoTime()).as("%d abonnement(s) aux signaux attendu(s)", nombre).isLessThan(limite);
            Thread.sleep(20);
        }
    }

    @Test
    @Timeout(30)
    @DisplayName("US-633 : un message écrit par HTTP — le téléphone de l'usager — est diffusé au fil ouvert de l'infirmière")
    void messageEcritParHttpDiffuse() throws Exception {
        StompSession intervenante = ouvrir("inf.tremblay", "ROLE_TS_INTERVENANT");
        CompletableFuture<Map<String, Object>> surLeFil =
                abonner(intervenante, "/topic/usagers/%s/messages".formatted(USAGER));
        attendreLesAbonnements("/topic/usagers/%s/messages".formatted(USAGER), 1);

        poster("/api/communication/usagers/%s/messages".formatted(USAGER), entetes(USAGER, "ROLE_TS_USAGER"),
                "{\"contenu\":\"J'ai le souffle court ce matin.\"}");

        Map<String, Object> message = surLeFil.get(10, TimeUnit.SECONDS);
        assertThat(message).containsEntry("contenu", "J'ai le souffle court ce matin.")
                .containsEntry("roleAuteur", "USAGER").containsKey("identifiant");
        intervenante.disconnect();
    }

    @Test
    @Timeout(30)
    @DisplayName("US-633 : le signal individuel parvient à l'infirmière hors du dossier, jamais à un autre établissement")
    void signalIndividuelDuMessage() throws Exception {
        StompSession intervenante = ouvrir("inf.tremblay", "ROLE_TS_INTERVENANT");
        StompSession ailleurs = ouvrir("inf.abitibi", "ROLE_TS_INTERVENANT", "SQ-AT");
        var signaux = recevoir(intervenante, SIGNAUX);
        var signauxDAilleurs = recevoir(ailleurs, SIGNAUX);
        attendreLesSignaux(2);

        poster("/api/communication/usagers/%s/messages".formatted(USAGER), entetes(USAGER, "ROLE_TS_USAGER"),
                "{\"contenu\":\"Pouvez-vous me rappeler ?\"}");

        Map<String, Object> signal = signaux.poll(10, TimeUnit.SECONDS);
        assertThat(signal).isNotNull().containsEntry("nature", "MESSAGE").containsEntry("usager", USAGER);
        assertThat(signal).as("le signal fait relire, il ne porte jamais le contenu").doesNotContainKey("contenu");
        assertThat(signauxDAilleurs.poll(500, TimeUnit.MILLISECONDS))
                .as("un autre établissement ne reçoit aucun signal de ce dossier").isNull();
        intervenante.disconnect();
        ailleurs.disconnect();
    }

    @Test
    @Timeout(30)
    @DisplayName("US-633 : la lecture par l'usager est signalée à l'infirmière — l'accusé de lecture arrive sans relevé")
    void signalDeLecture() throws Exception {
        Map<?, ?> envoi = poster("/api/communication/usagers/%s/messages".formatted(USAGER),
                entetes("inf.tremblay", "ROLE_TS_INTERVENANT"), "{\"contenu\":\"Je vous rappelle à 14 h.\"}");
        StompSession intervenante = ouvrir("inf.tremblay", "ROLE_TS_INTERVENANT");
        var signaux = recevoir(intervenante, SIGNAUX);
        attendreLesSignaux(1);

        http.exchange("/api/communication/messages/%s/lecture".formatted(envoi.get("identifiant")), HttpMethod.POST,
                new HttpEntity<>("{}", entetes(USAGER, "ROLE_TS_USAGER")), Void.class);

        Map<String, Object> signal = signaux.poll(10, TimeUnit.SECONDS);
        assertThat(signal).isNotNull().containsEntry("nature", "LECTURE").containsEntry("usager", USAGER);
        intervenante.disconnect();
    }

    @Test
    @Timeout(30)
    @DisplayName("US-633 : l'appel sonne sur le téléphone de l'usager par son signal; son refus revient à l'infirmière")
    @SuppressWarnings("unchecked")
    void signalDAppelEtRefus() throws Exception {
        String nature = null;
        for (Object valeur : http.exchange("/api/referentiels/nature-d-appel", HttpMethod.GET,
                new HttpEntity<>(entetes("inf.tremblay", "ROLE_TS_INTERVENANT")), List.class).getBody()) {
            if ("SUIVI_PROGRAMME".equals(((Map<?, ?>) valeur).get("code"))) {
                nature = String.valueOf(((Map<?, ?>) valeur).get("id"));
            }
        }
        StompSession usager = ouvrir(USAGER, "ROLE_TS_USAGER");
        StompSession intervenante = ouvrir("inf.tremblay", "ROLE_TS_INTERVENANT");
        var chezLUsager = recevoir(usager, SIGNAUX);
        var chezLIntervenante = recevoir(intervenante, SIGNAUX);
        attendreLesSignaux(2);

        Map<?, ?> acces = poster("/api/appels", entetes("inf.tremblay", "ROLE_TS_INTERVENANT"),
                "{\"usager\":\"%s\",\"nature\":\"%s\",\"avecVideo\":true}".formatted(USAGER, nature));
        String appel = String.valueOf(((Map<?, ?>) acces.get("appel")).get("identifiant"));

        Map<String, Object> sonnerie = chezLUsager.poll(10, TimeUnit.SECONDS);
        assertThat(sonnerie).isNotNull().containsEntry("nature", "APPEL");
        assertThat((Map<String, Object>) sonnerie.get("appel")).containsEntry("identifiant", appel).containsEntry("etat", "OUVERT");
        chezLIntervenante.clear();

        assertThat(http.exchange("/api/appels/%s/refus".formatted(appel), HttpMethod.POST,
                new HttpEntity<>("", entetes(USAGER, "ROLE_TS_USAGER")), Void.class).getStatusCode().value())
                .isEqualTo(204);

        Map<String, Object> refus = chezLIntervenante.poll(10, TimeUnit.SECONDS);
        assertThat(refus).isNotNull().containsEntry("nature", "APPEL");
        assertThat((Map<String, Object>) refus.get("appel")).containsEntry("identifiant", appel).containsEntry("etat", "REFUSE");
        usager.disconnect();
        intervenante.disconnect();
    }
}
