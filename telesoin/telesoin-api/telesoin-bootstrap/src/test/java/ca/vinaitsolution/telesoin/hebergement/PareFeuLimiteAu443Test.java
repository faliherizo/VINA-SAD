package ca.vinaitsolution.telesoin.hebergement;

import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.DEMARRAGE;
import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.IMAGE_NGINX;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.EmetteurJetonMedia;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.EmetteurJetonAvecRelais;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RelaisTurn;
import ca.vinaitsolution.telesoin.domain.communication.JetonAccesMedia;
import ca.vinaitsolution.telesoin.domain.communication.SessionAppel;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.EmpreinteMotDePasse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.CertificatsDEssai;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.DiffuseurTempsReel;
import ca.vinaitsolution.telesoin.persistance.EcouteJoignableDesConteneurs;
import ca.vinaitsolution.telesoin.persistance.SurPostgresReel;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.Timeout;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.MountableFile;

/**
 * Démonstration derrière un pare-feu limité au 443 (Devis 23.5, 23.10 — ADR-0048, ADR-0131, US-512), au bac à sable.
 *
 * <p>Le poste de l'organisme est simulé par un conteneur ({@code bac-a-sable/pare-feu-443}) dont le pare-feu
 * (iptables) refuse tout trafic sortant sauf TCP vers le 443, et dont le magasin de confiance ne connaît que
 * l'autorité d'essai. Un vrai Chromium y parcourt, par le seul 443 : l'interface, l'API, la voie temps réel
 * (WebSocket STOMP) et la visioconférence — signalisation LiveKit sur {@code /rtc} par le relais TLS, média par le
 * relais TURN sur TLS 443 (coturn, adresse IP dédiée, comme l'option retenue à l'ADR-0048).
 *
 * <p>Les composants sont ceux qui sont livrés : relais TLS ({@code relais-tls.conf.template}), nginx et en-têtes de
 * l'interface, LiveKit et sa configuration, relais TLS du serveur média; l'API est l'application complète, sur
 * PostgreSQL. La page de l'interface est une page minimale servie par le nginx de l'interface : le paquet Angular
 * lui-même est éprouvé par les essais de bout en bout de l'interface, non ici.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "telesoin.securite.entetes-de-developpement=false",
        "telesoin.tempsreel.origines=" + PareFeuLimiteAu443Test.ORIGINE,
        "telesoin.media.adresse=wss://" + PareFeuLimiteAu443Test.RELAIS,
        "telesoin.media.cle-api=" + PareFeuLimiteAu443Test.CLE_MEDIA,
        "telesoin.media.secret-api=" + PareFeuLimiteAu443Test.SECRET_MEDIA,
        "telesoin.media.relais.adresses=turns:" + PareFeuLimiteAu443Test.TURN + ":443?transport=tcp",
        "telesoin.media.relais.secret=" + PareFeuLimiteAu443Test.SECRET_TURN})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Poste limité au 443 : interface, API, temps réel et visio par le seul 443 (Devis 23.5, ADR-0131)")
class PareFeuLimiteAu443Test extends SurPostgresReel {

    static final String RELAIS = "relais.essai";
    static final String TURN = "turn.essai";
    static final String ORIGINE = "https://" + RELAIS;
    static final String CLE_MEDIA = "cle-essai";
    static final String SECRET_MEDIA = "secret-d-essai-du-serveur-media-sur-trente-deux-caracteres";
    static final String SECRET_TURN = "secret-d-essai-du-relais-turn-sur-trente-deux-caracteres";
    private static final String MOT_DE_PASSE = "Telesoin2026!";
    private static final Path INTERFACE = Path.of("../../telesoin-ui");
    private static final Path POSTE = Path.of("../../bac-a-sable/pare-feu-443");
    private static final Map<String, String> PORTS_PRIVILEGIES = Map.of("net.ipv4.ip_unprivileged_port_start", "0");

    @LocalServerPort private int port;
    @Autowired private DepotComptes comptes;
    @Autowired private EmpreinteMotDePasse empreintes;
    @Autowired private DepotUsagers usagers;
    @Autowired private DiffuseurTempsReel diffuseur;
    @Autowired private EmetteurJetonMedia emetteur;
    @Autowired private RelaisTurn relaisTurn;

    private Network reseau;
    private GenericContainer<?> outillage;
    private GenericContainer<?> api;
    private GenericContainer<?> ui;
    private GenericContainer<?> media;
    private GenericContainer<?> mediaTls;
    private GenericContainer<?> relais;
    private GenericContainer<?> turn;
    private GenericContainer<?> poste;
    private String adresseDuServeurMedia;

    @DynamicPropertySource
    static void ecouteJoignableDuRelaisDeLAPI(DynamicPropertyRegistry registre) {
        EcouteJoignableDesConteneurs.inscrire(registre);
    }

    /** La version d'un paquet au verrou de l'interface : celle que ses essais et son paquet de production emploient. */
    private static String versionVerrouillee(String paquet) throws IOException {
        String version = JsonMapper.builderWithJackson2Defaults().build().readTree(INTERFACE.resolve("package-lock.json").toFile())
                .at("/packages/node_modules~1" + paquet + "/version").asString();
        assertThat(version).as("%s au verrou de l'interface", paquet).isNotBlank();
        return version;
    }

    /**
     * Le nginx de l'interface, avec le client LiveKit de la version verrouillée, tiré du registre npm à la construction
     * de l'image : les node_modules de l'hôte manquent à la chaîne de livraison, qui n'installe pas l'interface pour
     * construire l'API.
     */
    private static ImageFromDockerfile imageDeLInterface(String versionPlaywright) throws IOException {
        return new ImageFromDockerfile("telesoin-interface-poste-limite-au-443-essai", false)
                .withFileFromString("Dockerfile", """
                        FROM mcr.microsoft.com/playwright:v%s-noble AS paquets
                        WORKDIR /paquets
                        RUN npm pack --silent livekit-client@%s && tar -xzf livekit-client-*.tgz
                        FROM %s
                        COPY --from=paquets /paquets/package/dist/livekit-client.umd.js /usr/share/nginx/html/
                        """.formatted(versionPlaywright, versionVerrouillee("livekit-client"), IMAGE_NGINX));
    }

    @BeforeAll
    @SuppressWarnings("resource") // arrêtés en fin de classe
    void demarrer() throws Exception {
        String versionPlaywright = versionVerrouillee("playwright-core");
        reseau = Network.newNetwork();
        outillage = BacASableDHebergement.outillage(reseau);
        outillage.start();
        CertificatsDEssai certificats = BacASableDHebergement.certificats(outillage, RELAIS, TURN, "media");

        api = new GenericContainer<>(IMAGE_NGINX).withNetwork(reseau).withNetworkAliases("api")
                // Hôte joint par la passerelle de Docker : exposeHostPorts, global à la JVM, empêcherait les relais TLS
                // à espace réseau partagé de démarrer.
                .withExtraHost("host.docker.internal", "host-gateway")
                .withCopyToContainer(Transferable.of("""
                        worker_processes 1;
                        error_log /dev/stderr notice;
                        pid /tmp/nginx.pid;
                        events { worker_connections 256; }
                        stream { server { listen 8080; proxy_pass host.docker.internal:%d; proxy_timeout 1h; } }
                        """.formatted(port)), "/etc/nginx/nginx.conf")
                .waitingFor(Wait.forLogMessage(".*start worker process.*", 1).withStartupTimeout(DEMARRAGE));
        ui = new GenericContainer<>(imageDeLInterface(versionPlaywright)).withNetwork(reseau).withNetworkAliases("ui")
                .withCopyFileToContainer(MountableFile.forHostPath(INTERFACE.resolve("nginx.conf")),
                        "/etc/nginx/conf.d/default.conf")
                .withCopyFileToContainer(MountableFile.forHostPath(INTERFACE.resolve("entetes-securite.conf")),
                        "/etc/nginx/entetes-securite.conf")
                .withCopyFileToContainer(MountableFile.forHostPath(INTERFACE.resolve("amont-api.conf")),
                        "/etc/nginx/amont-api.conf")
                .withCopyFileToContainer(MountableFile.forHostPath(INTERFACE.resolve("politique-contenu.conf")),
                        "/etc/nginx/politique-contenu.conf")
                .withCopyToContainer(Transferable.of("""
                        <!doctype html><html lang="fr"><head><meta charset="utf-8"><title>Télésoin</title>
                        <script src="/livekit-client.umd.js"></script></head><body><main>Télésoin</main></body></html>
                        """), "/usr/share/nginx/html/index.html")
                .waitingFor(Wait.forLogMessage(".*start worker process.*", 1).withStartupTimeout(DEMARRAGE));
        media = ServeurMediaEnTlsTest.serveurMedia(reseau, CLE_MEDIA, SECRET_MEDIA);
        api.start();
        ui.start();
        media.start();
        mediaTls = BacASableDHebergement.relaisTlsDeService(media, certificats, 7443, 7880);
        mediaTls.start();
        adresseDuServeurMedia = adresseSurLeReseau(media);

        relais = new GenericContainer<>(IMAGE_NGINX).withNetwork(reseau).withNetworkAliases(RELAIS)
                .withCopyFileToContainer(MountableFile.forHostPath(
                        BacASableDHebergement.outil("tls/relais-tls.conf.template")),
                        "/etc/nginx/templates/default.conf.template")
                .withCopyToContainer(Transferable.of(certificats.certificat(), 0644), "/certificats/public.crt")
                .withCopyToContainer(Transferable.of(certificats.cle(), 0644), "/certificats/private.key")
                .withCopyToContainer(Transferable.of(certificats.autorite(), 0644), "/certificats/ca.crt")
                .withEnv("TELESOIN_TLS_AMONT", "http://ui:8080")
                .withEnv("TELESOIN_TLS_MEDIA_AMONT", "https://media:7443")
                .withEnv("TELESOIN_TLS_HOTE_PUBLIC", RELAIS)
                .withEnv("TELESOIN_TLS_PORT_PUBLIC", "443")
                .withEnv("TELESOIN_TLS_PORT_ECOUTE", "443")
                .withEnv("TELESOIN_TLS_RESOLVEUR", "127.0.0.11")
                .withCreateContainerCmdModifier(commande -> commande.getHostConfig().withSysctls(PORTS_PRIVILEGIES))
                .waitingFor(Wait.forLogMessage(".*start worker process.*", 1).withStartupTimeout(DEMARRAGE));
        turn = new GenericContainer<>("coturn/coturn:4.6.3").withNetwork(reseau).withNetworkAliases(TURN)
                .withCopyToContainer(Transferable.of(certificats.certificat(), 0644), "/etc/coturn/public.crt")
                .withCopyToContainer(Transferable.of(certificats.cle(), 0644), "/etc/coturn/private.key")
                .withCommand("-n", "--no-cli", "--fingerprint", "--use-auth-secret",
                        "--static-auth-secret=" + SECRET_TURN, "--realm=" + TURN,
                        "--no-udp", "--no-tcp", "--no-dtls", "--no-tlsv1", "--no-tlsv1_1",
                        "--tls-listening-port=443", "--cert=/etc/coturn/public.crt", "--pkey=/etc/coturn/private.key",
                        "--no-multicast-peers", "--denied-peer-ip=0.0.0.0-255.255.255.255",
                        "--allowed-peer-ip=" + adresseDuServeurMedia, "--min-port=49160", "--max-port=49200",
                        "--log-file=stdout", "--verbose")
                .withCreateContainerCmdModifier(commande -> commande.getHostConfig().withSysctls(PORTS_PRIVILEGIES))
                .waitingFor(Wait.forLogMessage(".*(TLS|tls).*443.*", 1).withStartupTimeout(DEMARRAGE));
        relais.start();
        turn.start();

        poste = new GenericContainer<>(new ImageFromDockerfile("telesoin-poste-limite-au-443-essai", false)
                .withFileFromPath(".", POSTE).withBuildArg("VERSION_PLAYWRIGHT", versionPlaywright))
                .withNetwork(reseau)
                .withCopyToContainer(Transferable.of(certificats.autorite(), 0644), "/poste/ca.crt")
                .withCopyFileToContainer(MountableFile.forHostPath(POSTE.resolve("parcours.mjs")),
                        "/poste/parcours.mjs")
                .withCreateContainerCmdModifier(commande -> commande.getHostConfig().withCapAdd(
                        com.github.dockerjava.api.model.Capability.NET_ADMIN))
                .waitingFor(Wait.forSuccessfulCommand("iptables -S OUTPUT | grep -q 'dport 443'")
                        .withStartupTimeout(DEMARRAGE));
        poste.start();
    }

    private static String adresseSurLeReseau(GenericContainer<?> conteneur) {
        return conteneur.getContainerInfo().getNetworkSettings().getNetworks().values().iterator().next()
                .getIpAddress();
    }

    @AfterAll
    void arreter() {
        for (GenericContainer<?> conteneur : new GenericContainer<?>[] {poste, turn, relais, mediaTls, media, ui, api,
            outillage}) {
            if (conteneur != null) {
                conteneur.stop();
            }
        }
        if (reseau != null) {
            reseau.close();
        }
    }

    private String compte(IdentifiantEtablissement ou) {
        String identifiant = "inf.pare-feu." + ou.code().toLowerCase();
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

    @Test
    @Timeout(900)
    @DisplayName("par le seul 443 : interface, API, WebSocket temps réel et visio (signalisation et média TURN/TLS)")
    void parcoursDuPosteLimiteAu443() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String intervenante = compte(ici);
        IdentifiantUsager usager = usagerDe(ici);
        SessionAppel appel = SessionAppel.ouvrir(new SessionAppel.Ouverture(usager, ici,
                new IdentifiantValeur(UUID.randomUUID()), true, intervenante, null), Instant.now());
        // Comme PasserUnAppel en production : le relais TURN s'ajoute au jeton LiveKit (ConfigurationCasDUtilisation).
        JetonAccesMedia jeton = new EmetteurJetonAvecRelais(emetteur, relaisTurn).emettre(appel, intervenante, true);
        assertThat(jeton.relais()).as("l'API annonce le relais TURN/TLS 443").isNotEmpty();

        ObjectMapper json = JsonMapper.builderWithJackson2Defaults().build();
        poste.copyFileToContainer(Transferable.of(json.writeValueAsBytes(Map.of(
                "origine", ORIGINE, "relais", RELAIS,
                "compte", Map.of("identifiant", intervenante, "motDePasse", MOT_DE_PASSE),
                "destination", "/topic/usagers/%s/messages".formatted(usager),
                "media", Map.of("adresse", jeton.adresseServeur(), "jeton", jeton.jeton(),
                        "relais", jeton.relais().stream().map(acces -> Map.of("adresses", acces.adresses(),
                                "utilisateur", acces.utilisateur(), "motDePasse", acces.motDePasse())).toList()),
                "interdits", List.of(
                        Map.of("nom", "mediaTcpDirect", "hote", "media", "port", 7981),
                        Map.of("nom", "mediaSignalisationDirecte", "hote", "media", "port", 7443),
                        Map.of("nom", "relaisHttp", "hote", RELAIS, "port", 8080),
                        Map.of("nom", "apiDirecte", "hote", "api", "port", 8080))))),
                "/poste/donnees.json");

        // Le fil reçoit une diffusion chaque seconde tant que le parcours tourne : il s'y abonne quand il veut.
        ScheduledExecutorService diffusion = Executors.newSingleThreadScheduledExecutor();
        diffusion.scheduleAtFixedRate(() -> diffuseur.diffuserUnMessage(usager.toString(),
                Map.of("contenu", "Diffusé au poste limité au 443")), 0, 1, TimeUnit.SECONDS);
        ExecResult execution;
        try {
            execution = poste.execInContainer("node", "/poste/parcours.mjs");
        } finally {
            diffusion.shutdownNow();
        }
        assertThat(execution.getExitCode()).as(execution.getStderr()).isZero();
        String sortie = execution.getStdout().strip();
        JsonNode resultat = json.readTree(sortie.substring(sortie.lastIndexOf('\n') + 1));

        assertThat(resultat.at("/interface/statut").asInt()).as(sortie).isEqualTo(200);
        assertThat(resultat.at("/interface/titre").asString()).isEqualTo("Télésoin");
        assertThat(resultat.at("/interface/hsts").asString()).contains("max-age=63072000");
        assertThat(resultat.at("/api/ouverture").asInt()).as(sortie).isEqualTo(200);
        assertThat(resultat.at("/api/lecture").asInt()).as(sortie).isEqualTo(200);
        assertThat(resultat.at("/tempsReel/etat").asString()).as(sortie).isEqualTo("recu");
        assertThat(resultat.at("/tempsReel/corps").asString()).contains("Diffusé au poste limité au 443");
        assertThat(resultat.at("/visio/etat").asString()).as(sortie).isEqualTo("connected");
        assertThat(resultat.at("/visio/publie").asBoolean()).as(sortie).isTrue();
        assertThat(turn.getLogs()).as("le média passe par le relais TURN/TLS 443")
                .contains("ALLOCATE processed, success").contains(adresseDuServeurMedia);
        for (String interdit : List.of("mediaTcpDirect", "mediaSignalisationDirecte", "relaisHttp", "apiDirecte")) {
            assertThat(resultat.at("/pareFeu/" + interdit).asBoolean()).as(interdit + " : " + sortie).isFalse();
        }
        assertThat(resultat.at("/pareFeu/relais443").asBoolean()).isTrue();
    }
}
