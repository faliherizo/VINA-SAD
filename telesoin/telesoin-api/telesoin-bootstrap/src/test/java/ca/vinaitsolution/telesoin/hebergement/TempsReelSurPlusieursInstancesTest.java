package ca.vinaitsolution.telesoin.hebergement;

import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.DEMARRAGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.ApplicationTelesoin;
import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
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
import ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.CertificatsDEssai;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.CourtierDesDiffusions;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.DiffuseurTempsReel;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RegistreDePresenceEnBase;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RelaisVersUnCourtierExterne;
import ca.vinaitsolution.telesoin.infrastructure.transport.AutoriteDesLiensInternes;
import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.DefaultSingletonBeanRegistry;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureTestRestTemplate;
import org.springframework.boot.resttestclient.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompReactorNettyCodec;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.messaging.tcp.TcpConnection;
import org.springframework.messaging.tcp.TcpConnectionHandler;
import org.springframework.messaging.tcp.reactor.ReactorNettyTcpClient;
import org.springframework.messaging.Message;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;

/**
 * Le temps réel servi par deux instances de l'API, reliées par un courtier STOMP externe joint en TLS (Devis 6.7 —
 * ADR-0022, ADR-0131, US-510).
 *
 * <p>L'instance A est le contexte de l'essai; l'instance B, une seconde application complète sur la même base et le
 * même courtier, avec son propre serveur. Le courtier est ActiveMQ Artemis (image officielle), n'écoutant que sur sa
 * boucle locale, derrière le relais TLS livré qui partage son espace réseau — la configuration du profil
 * « courtier » du docker-compose. Chaque instance ne voit de l'autre que ce qui passe par le courtier.
 */
@AutoConfigureTestRestTemplate
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "telesoin.securite.entetes-de-developpement=false")
@DisplayName("Temps réel sur deux instances par un courtier externe en TLS (ADR-0131)")
// Le contexte de l'instance A n'appartient qu'à cette classe (son courtier n'existe que pendant elle) : gardé au
// cache, son relais STOMP survivrait au courtier arrêté et tenterait de s'y reconnecter jusqu'à la fin de la JVM,
// une ligne « TCP connection failure » toutes les cinq secondes dans le journal de la construction.
@DirtiesContext
class TempsReelSurPlusieursInstancesTest extends SurPostgresReel {

    private static final String MOT_DE_PASSE = "Telesoin2026!";
    private static final String UTILISATEUR_DU_COURTIER = "telesoin";
    private static final String MOT_DE_PASSE_DU_COURTIER = "courtier-d-essai";
    private static final int STOMP_LOCAL = 61613;
    private static final int STOMP_TLS = 61614;

    private static Network reseau;
    private static GenericContainer<?> outillage;
    private static GenericContainer<?> courtier;
    private static GenericContainer<?> relais;
    private static Path autorite;
    private static Path autreAutorite;
    private static ConfigurableApplicationContext instanceB;
    private static TestRestTemplate httpB;
    private static int portB;
    private static boolean courtierLieAuContexteDeA;

    @LocalServerPort private int portA;
    @Autowired private TestRestTemplate http;
    @Autowired private Environment environnement;
    @Autowired private DepotComptes comptes;
    @Autowired private EmpreinteMotDePasse empreintes;
    @Autowired private DepotUsagers usagers;
    @Autowired private CourtierDesDiffusions courtierDeA;
    @Autowired private RegistreDePresence presenceDeA;
    @Autowired private ConfigurableApplicationContext contexteDeA;

    /** Courtier et relais TLS, démarrés une fois avant le contexte qui les désigne. */
    @SuppressWarnings("resource") // arrêtés en fin de classe
    private static synchronized void demarrerLeCourtier() throws Exception {
        if (courtier != null) {
            return;
        }
        reseau = Network.newNetwork();
        outillage = BacASableDHebergement.outillage(reseau);
        outillage.start();
        CertificatsDEssai certificats = BacASableDHebergement.certificats(outillage, "courtier-temps-reel");
        autorite = Files.createTempFile("autorite-courtier", ".crt");
        Files.write(autorite, certificats.autorite());
        autreAutorite = Files.createTempFile("autre-autorite-courtier", ".crt");
        Files.write(autreAutorite, BacASableDHebergement.certificats(outillage, "courtier-temps-reel").autorite());
        courtier = courtierArtemis(reseau).withExposedPorts(STOMP_LOCAL, STOMP_TLS);
        courtier.start();
        relais = BacASableDHebergement.relaisTlsDeService(courtier, certificats, STOMP_TLS, STOMP_LOCAL);
        relais.start();
    }

    /** ActiveMQ Artemis, accepteurs sur la boucle locale seulement, comme au profil « courtier » du docker-compose. */
    @SuppressWarnings("resource") // arrêté par l'appelant
    static GenericContainer<?> courtierArtemis(Network reseau) {
        return new GenericContainer<>("apache/activemq-artemis:2.40.0").withNetwork(reseau)
                .withNetworkAliases("courtier-temps-reel")
                .withEnv("ARTEMIS_USER", UTILISATEUR_DU_COURTIER)
                .withEnv("ARTEMIS_PASSWORD", MOT_DE_PASSE_DU_COURTIER)
                .withEnv("EXTRA_ARGS", "--host 127.0.0.1 --http-host 127.0.0.1 --relax-jolokia "
                        + "--no-amqp-acceptor --no-mqtt-acceptor --no-hornetq-acceptor")
                .waitingFor(Wait.forLogMessage(".*AMQ221007.*", 1).withStartupTimeout(DEMARRAGE));
    }

    @DynamicPropertySource
    static void designerLeCourtier(DynamicPropertyRegistry registre) {
        registre.add("telesoin.tempsreel.courtier.hote", apresDemarrage(() -> courtier.getHost()));
        registre.add("telesoin.tempsreel.courtier.port", apresDemarrage(() -> courtier.getMappedPort(STOMP_TLS)));
        registre.add("telesoin.tempsreel.courtier.utilisateur", () -> UTILISATEUR_DU_COURTIER);
        registre.add("telesoin.tempsreel.courtier.mot-de-passe", () -> MOT_DE_PASSE_DU_COURTIER);
        registre.add("telesoin.tempsreel.courtier.autorite", apresDemarrage(() -> autorite.toString()));
        registre.add("telesoin.liens-internes.tls-exige", () -> "true");
    }

    /** La valeur, une fois le courtier démarré — quel que soit l'ordre dans lequel Spring lit les propriétés. */
    private static java.util.function.Supplier<Object> apresDemarrage(java.util.function.Supplier<Object> valeur) {
        return () -> {
            try {
                demarrerLeCourtier();
            } catch (Exception echec) {
                throw new IllegalStateException("courtier d'essai non démarré", echec);
            }
            return valeur.get();
        };
    }

    @BeforeEach
    void demarrerLInstanceB() {
        if (!courtierLieAuContexteDeA) {
            // Le courtier s'arrête à la fermeture du contexte A, en destruction de singletons : après l'arrêt des
            // composants à cycle de vie, donc après son relais STOMP, qui ne le cherche plus.
            ((DefaultSingletonBeanRegistry) contexteDeA.getBeanFactory()).registerDisposableBean(
                    "courtierDEssaiDesDeuxInstances", TempsReelSurPlusieursInstancesTest::arreterLeCourtier);
            courtierLieAuContexteDeA = true;
        }
        if (instanceB != null) {
            return;
        }
        instanceB = new SpringApplicationBuilder(ApplicationTelesoin.class)
                .profiles("test-postgres")
                .run("--spring.datasource.url=" + environnement.getProperty("spring.datasource.url"),
                        "--spring.datasource.username=" + environnement.getProperty("spring.datasource.username"),
                        "--spring.datasource.password=" + environnement.getProperty("spring.datasource.password"),
                        "--spring.datasource.driver-class-name=org.postgresql.Driver",
                        "--spring.datasource.hikari.maximum-pool-size=4",
                        "--spring.liquibase.enabled=false",
                        "--telesoin.securite.entetes-de-developpement=false",
                        "--telesoin.tempsreel.courtier.hote=" + courtier.getHost(),
                        "--telesoin.tempsreel.courtier.port=" + courtier.getMappedPort(STOMP_TLS),
                        "--telesoin.tempsreel.courtier.utilisateur=" + UTILISATEUR_DU_COURTIER,
                        "--telesoin.tempsreel.courtier.mot-de-passe=" + MOT_DE_PASSE_DU_COURTIER,
                        "--telesoin.tempsreel.courtier.autorite=" + autorite,
                        "--telesoin.liens-internes.tls-exige=true",
                        "--server.port=0");
        portB = ((WebServerApplicationContext) instanceB).getWebServer().getPort();
        httpB = new TestRestTemplate();
        httpB.setUriTemplateHandler(new org.springframework.web.util.DefaultUriBuilderFactory(
                "http://127.0.0.1:" + portB));
    }

    @AfterAll
    static void arreter() throws Exception {
        if (instanceB != null) {
            instanceB.close();
            instanceB = null;
        }
        if (!courtierLieAuContexteDeA) {
            arreterLeCourtier();
        }
    }

    /** Courtier, relais TLS, outillage et autorités d'essai : après les deux instances qui s'y relient. */
    private static void arreterLeCourtier() throws Exception {
        courtierLieAuContexteDeA = false;
        for (GenericContainer<?> conteneur : new GenericContainer<?>[] {relais, courtier, outillage}) {
            if (conteneur != null) {
                conteneur.stop();
            }
        }
        if (reseau != null) {
            reseau.close();
        }
        for (Path fichier : new Path[] {autorite, autreAutorite}) {
            if (fichier != null) {
                Files.deleteIfExists(fichier);
            }
        }
    }

    /** Session observée : rend la première trame ERROR, ou la perte de la connexion qui la suit. */
    private static final class SessionObservee extends StompSessionHandlerAdapter {
        final CompletableFuture<String> refus = new CompletableFuture<>();

        @Override
        public Type getPayloadType(StompHeaders entetes) {
            return byte[].class;
        }

        @Override
        public void handleFrame(StompHeaders entetes, Object charge) {
            refus.complete(String.valueOf(entetes.getFirst("message")));
        }

        @Override
        public void handleException(StompSession session, StompCommand commande, StompHeaders entetes,
                                    byte[] charge, Throwable erreur) {
            refus.complete(String.valueOf(erreur.getMessage()));
        }

        @Override
        public void handleTransportError(StompSession session, Throwable erreur) {
            refus.complete("transport : " + erreur);
        }
    }

    private String compte(IdentifiantEtablissement ou, String prefixe) {
        String identifiant = prefixe + "." + ou.code().toLowerCase();
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(identifiant, null, ou,
                "Compte d'essai", Set.of(Role.ROLE_TS_INTERVENANT), empreintes.calculer(MOT_DE_PASSE), false),
                Instant.now()));
        return identifiant;
    }

    private IdentifiantUsager usagerDe(IdentifiantEtablissement ou) {
        Usager usager = Usager.inscrire(ou, new Usager.Identite(new NumeroAssuranceMaladie("TREL48531216"),
                        "Tremblay", "Lucie", LocalDate.of(1948, 5, 31), null, null),
                SourceUsager.SAISIE_MANUELLE, Instant.now(), "essai");
        usagers.enregistrer(usager);
        return usager.identifiant();
    }

    /** Ouvre une session par mot de passe sur l'instance donnée et rend le témoin. */
    private static String temoinDeSession(TestRestTemplate client, String identifiant) {
        HttpHeaders entetes = new HttpHeaders();
        entetes.setContentType(MediaType.APPLICATION_JSON);
        ResponseEntity<String> reponse = client.exchange("/api/session", HttpMethod.POST, new HttpEntity<>("""
                {"identifiant":"%s","motDePasse":"%s"}""".formatted(identifiant, MOT_DE_PASSE), entetes), String.class);
        assertThat(reponse.getStatusCode()).isEqualTo(HttpStatus.OK);
        return reponse.getHeaders().get(HttpHeaders.SET_COOKIE).stream()
                .map(temoin -> temoin.split(";", 2)[0])
                .filter(temoin -> temoin.startsWith("JSESSIONID="))
                .findFirst().orElseThrow();
    }

    private static StompSession connecter(int port, String temoin, SessionObservee observee) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new MappingJackson2MessageConverter());
        WebSocketHttpHeaders poigneeDeMain = new WebSocketHttpHeaders();
        if (temoin != null) {
            poigneeDeMain.add(HttpHeaders.COOKIE, temoin);
        }
        return client.connectAsync("ws://localhost:%d/ws/telesoin".formatted(port), poigneeDeMain, new StompHeaders(),
                observee).get(30, TimeUnit.SECONDS);
    }

    private static CompletableFuture<Map<String, Object>> ecouter(StompSession session, String destination) {
        CompletableFuture<Map<String, Object>> recu = new CompletableFuture<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders entetes) {
                return Map.class;
            }

            @Override
            @SuppressWarnings("unchecked")
            public void handleFrame(StompHeaders entetes, Object charge) {
                recu.complete((Map<String, Object>) charge);
            }
        });
        return recu;
    }

    /** Diffuse depuis B, à répétition, jusqu'à ce que l'abonné de A reçoive : l'abonnement se propage au courtier. */
    private static Map<String, Object> diffuserDepuisBJusquaReception(CompletableFuture<Map<String, Object>> fil,
                                                                      Runnable diffusion) {
        Awaitility.await().atMost(60, TimeUnit.SECONDS).pollInterval(1, TimeUnit.SECONDS).until(() -> {
            diffusion.run();
            return fil.isDone();
        });
        return fil.join();
    }

    @Test
    @Timeout(240)
    @DisplayName("un abonné de l'instance A reçoit le message diffusé par l'instance B")
    void abonneDeAReçoitCeQueBDiffuse() throws Exception {
        assertThat(courtierDeA).isInstanceOf(RelaisVersUnCourtierExterne.class);
        IdentifiantEtablissement ici = nouvelEtablissement();
        String intervenante = compte(ici, "inf.multi");
        IdentifiantUsager usager = usagerDe(ici);
        StompSession surA = connecter(portA, temoinDeSession(http, intervenante), new SessionObservee());

        CompletableFuture<Map<String, Object>> fil = ecouter(surA, "/topic/usagers/%s/messages".formatted(usager));
        DiffuseurTempsReel diffuseurDeB = instanceB.getBean(DiffuseurTempsReel.class);

        assertThat(diffuserDepuisBJusquaReception(fil, () -> diffuseurDeB.diffuserUnMessage(usager.toString(),
                Map.of("contenu", "Publié par l'instance B")))).containsEntry("contenu", "Publié par l'instance B");
        surA.disconnect();
    }

    @Test
    @Timeout(240)
    @DisplayName("la présence est partagée : connectée à B, la personne est joignable vue de A; déconnectée, elle ne l'est plus (ADR-0191)")
    void presencePartageeEntreLesInstances() throws Exception {
        assertThat(presenceDeA).isInstanceOf(RegistreDePresenceEnBase.class);
        assertThat(instanceB.getBean(RegistreDePresence.class)).isInstanceOf(RegistreDePresenceEnBase.class);
        IdentifiantEtablissement ici = nouvelEtablissement();
        String intervenante = compte(ici, "inf.presence");
        assertThat(presenceDeA.estEnLigne(intervenante)).isFalse();

        StompSession surB = connecter(portB, temoinDeSession(httpB, intervenante), new SessionObservee());
        attendreQue(() -> presenceDeA.estEnLigne(intervenante));
        assertThat(presenceDeA.enLigne()).contains(intervenante);

        surB.disconnect();
        attendreQue(() -> !presenceDeA.estEnLigne(intervenante));
        assertThat(presenceDeA.enLigne()).doesNotContain(intervenante);
    }

    /** La connexion et la déconnexion sont traitées par B après la réponse du client : on les attend, bornées. */
    private static void attendreQue(java.util.function.BooleanSupplier condition) throws InterruptedException {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("condition atteinte dans les 20 s").isLessThan(limite);
            Thread.sleep(100);
        }
    }

    @Test
    @Timeout(240)
    @DisplayName("une notification individuelle émise par B parvient à l'utilisateur connecté à A, et à lui seul")
    void fileIndividuelleEntreInstances() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String destinataire = compte(ici, "inf.notifiee");
        String voisine = compte(ici, "inf.voisine");
        StompSession surA = connecter(portA, temoinDeSession(http, destinataire), new SessionObservee());
        StompSession voisineSurA = connecter(portA, temoinDeSession(http, voisine), new SessionObservee());
        CompletableFuture<Map<String, Object>> notifications = ecouter(surA, "/user/queue/notifications");
        CompletableFuture<Map<String, Object>> chezLaVoisine = ecouter(voisineSurA, "/user/queue/notifications");
        SimpMessagingTemplate messagerieDeB = instanceB.getBean(SimpMessagingTemplate.class);

        assertThat(diffuserDepuisBJusquaReception(notifications, () -> messagerieDeB.convertAndSendToUser(
                destinataire, "/queue/notifications", Map.of("titre", "Notification émise par B"))))
                .containsEntry("titre", "Notification émise par B");
        Thread.sleep(1_000);
        assertThat(chezLaVoisine).as("la file individuelle d'un autre utilisateur ne reçoit rien").isNotDone();
        surA.disconnect();
        voisineSurA.disconnect();
    }

    @Test
    @Timeout(240)
    @DisplayName("cloisonnement préservé : l'abonnement au fil d'un autre établissement est refusé, rien n'est reçu")
    void cloisonnementPreserve() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantEtablissement ailleurs = nouvelEtablissement();
        String intervenanteDIci = compte(ici, "inf.cloison");
        String intervenanteDAilleurs = compte(ailleurs, "inf.ailleurs");
        IdentifiantUsager usagerDAilleurs = usagerDe(ailleurs);

        // Un abonné légitime, sur A, prouve que la diffusion de B circule bien.
        StompSession legitime = connecter(portA, temoinDeSession(http, intervenanteDAilleurs), new SessionObservee());
        CompletableFuture<Map<String, Object>> filLegitime =
                ecouter(legitime, "/topic/usagers/%s/messages".formatted(usagerDAilleurs));
        // L'intervenante d'un autre établissement, sur A, tente l'abonnement au même fil.
        SessionObservee observee = new SessionObservee();
        StompSession intruse = connecter(portA, temoinDeSession(http, intervenanteDIci), observee);
        CompletableFuture<Map<String, Object>> filIntrus =
                ecouter(intruse, "/topic/usagers/%s/messages".formatted(usagerDAilleurs));
        assertThat(observee.refus.get(30, TimeUnit.SECONDS)).isNotBlank();

        DiffuseurTempsReel diffuseurDeB = instanceB.getBean(DiffuseurTempsReel.class);
        diffuserDepuisBJusquaReception(filLegitime, () -> diffuseurDeB.diffuserUnMessage(usagerDAilleurs.toString(),
                Map.of("contenu", "Pour l'établissement d'ailleurs seulement")));
        Thread.sleep(1_000);
        assertThat(filIntrus).as("le fil d'un usager d'un autre établissement ne parvient jamais").isNotDone();
        legitime.disconnect();
    }

    @Test
    @Timeout(120)
    @DisplayName("authentification inchangée : sans session, la poignée de main est refusée sur chaque instance")
    void authentificationInchangee() {
        for (int port : new int[] {portA, portB}) {
            assertThatThrownBy(() -> connecter(port, null, new SessionObservee())).hasStackTraceContaining("401");
        }
    }

    @Test
    @Timeout(120)
    @DisplayName("un envoi direct au courtier, par un client connecté à B, est refusé : rien ne paraît sur A")
    void envoiDirectAuCourtierRefuse() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String intervenante = compte(ici, "inf.direct");
        IdentifiantUsager usager = usagerDe(ici);
        StompSession ecoute = connecter(portA, temoinDeSession(http, intervenante), new SessionObservee());
        CompletableFuture<Map<String, Object>> fil = ecouter(ecoute, "/topic/usagers/%s/messages".formatted(usager));

        SessionObservee observee = new SessionObservee();
        StompSession faussaire = connecter(portB, temoinDeSession(httpB, intervenante), observee);
        faussaire.send("/topic/usagers/%s/messages".formatted(usager), Map.of("contenu", "Faux message"));

        assertThat(observee.refus.get(30, TimeUnit.SECONDS)).isNotBlank();
        Thread.sleep(1_000);
        assertThat(fil).isNotDone();
        ecoute.disconnect();
    }

    @Test
    @Timeout(120)
    @DisplayName("le courtier ne s'ouvre qu'en TLS vérifié : une autre autorité est refusée, l'autorité attendue admise")
    void lienVersLeCourtierChiffre() throws Exception {
        assertThat(outillage.execInContainer("sh", "-c", "nc -z -w 5 courtier-temps-reel " + STOMP_LOCAL)
                .getExitCode()).as("STOMP en clair joignable depuis le réseau").isNotZero();
        assertThat(ouvrirVersLeCourtier(autorite)).as("autorité attendue").succeedsWithin(60, TimeUnit.SECONDS);
        assertThat(ouvrirVersLeCourtier(autreAutorite)).as("autre autorité").failsWithin(60, TimeUnit.SECONDS);
    }

    /** Ouvre, comme le relais, une connexion TCP + TLS au courtier; achevée à la connexion, en échec au refus. */
    private static CompletableFuture<Void> ouvrirVersLeCourtier(Path fichier) {
        RelaisVersUnCourtierExterne relaisDEssai = new RelaisVersUnCourtierExterne(new RelaisVersUnCourtierExterne.Acces(
                courtier.getHost(), courtier.getMappedPort(STOMP_TLS), UTILISATEUR_DU_COURTIER,
                MOT_DE_PASSE_DU_COURTIER, Optional.of(AutoriteDesLiensInternes.depuis(fichier))));
        ReactorNettyTcpClient<byte[]> client = new ReactorNettyTcpClient<>(relaisDEssai::joindre,
                new StompReactorNettyCodec());
        CompletableFuture<Void> etablie = new CompletableFuture<>();
        client.connectAsync(new TcpConnectionHandler<>() {
            @Override
            public void afterConnected(TcpConnection<byte[]> connexion) {
                etablie.complete(null);
                connexion.close();
            }

            @Override
            public void afterConnectFailure(Throwable echec) {
                etablie.completeExceptionally(echec);
            }

            @Override
            public void handleMessage(Message<byte[]> message) {
                // Aucune trame attendue : la connexion est fermée aussitôt établie.
            }

            @Override
            public void handleFailure(Throwable echec) {
                etablie.completeExceptionally(echec);
            }

            @Override
            public void afterConnectionClosed() {
                etablie.completeExceptionally(new IllegalStateException("connexion fermée avant d'être établie"));
            }
        });
        return etablie.whenComplete((resultat, echec) -> client.shutdownAsync());
    }
}
