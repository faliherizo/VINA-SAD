package ca.vinaitsolution.telesoin.hebergement;

import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.DEMARRAGE;
import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.IMAGE_NGINX;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.CertificatsDEssai;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

/**
 * Terminaison TLS en bac à sable (Devis 16.9, 23.10 — ADR-0107, US-459) : le relais livré
 * ({@code outils/tls/relais-tls.conf.template}) devant la configuration réelle du nginx de l'interface, qui relaie
 * {@code /api} et {@code /ws} vers une API d'essai renvoyant les en-têtes qu'elle reçoit.
 *
 * <p>Les protocoles et suites refusés sont éprouvés par {@code openssl s_client}, abaissé au niveau de sécurité 0 :
 * c'est le serveur qui doit refuser, non le client qui s'abstient de proposer — d'où l'exigence de l'alerte du
 * serveur dans la réponse, et non d'un simple échec.
 */
@EssaiDIntegration
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Relais TLS 1.2+/1.3, HSTS et en-têtes de certificat client effacés (Devis 16.9, ADR-0107)")
class RelaisTlsTest {

    private static final String PORT_PUBLIC = "4443";
    private static final String HOTE_PUBLIC = "telesoin.essai.example:4443";
    private static final String API_D_ESSAI = """
            server {
                listen 8080;
                location / {
                    default_type text/plain;
                    return 200 "proto=$http_x_forwarded_proto\\nport=$http_x_forwarded_port\\nhote=$http_x_forwarded_host\\n\
            pour=$http_x_forwarded_for\\nx-client-cert=$http_x_client_cert\\nx-ssl-client-cert=$http_x_ssl_client_cert\\n\
            x-ssl-client-verify=$http_x_ssl_client_verify\\nx-forwarded-client-cert=$http_x_forwarded_client_cert\\n";
                }
            }
            """;
    private static final String[] EN_TETES_FORGES = {
        "X-Client-Cert", "-----BEGIN%20CERTIFICATE-----forge",
        "X-SSL-Client-Cert", "forge", "X-SSL-Client-Verify", "SUCCESS",
        "X-Forwarded-Client-Cert", "Hash=forge", "X-Forwarded-Proto", "http", "X-Forwarded-Port", "80",
        "X-Forwarded-For", "10.6.6.6"};

    private Network reseau;
    private GenericContainer<?> outillage;
    private GenericContainer<?> api;
    private GenericContainer<?> ui;
    private GenericContainer<?> relais;
    private HttpClient client;

    @BeforeAll
    @SuppressWarnings("resource") // arrêtés en fin de classe
    void demarrer() throws Exception {
        reseau = Network.newNetwork();
        outillage = BacASableDHebergement.outillage(reseau);
        outillage.start();
        CertificatsDEssai certificats = BacASableDHebergement.certificats(outillage, "relais");

        api = new GenericContainer<>(IMAGE_NGINX).withNetwork(reseau).withNetworkAliases("api")
                .withCopyToContainer(Transferable.of(API_D_ESSAI), "/etc/nginx/conf.d/default.conf")
                .waitingFor(Wait.forLogMessage(".*start worker process.*", 1).withStartupTimeout(DEMARRAGE));
        ui = new GenericContainer<>(IMAGE_NGINX).withNetwork(reseau).withNetworkAliases("ui")
                .withCopyFileToContainer(fichierDeLInterface("nginx.conf"), "/etc/nginx/conf.d/default.conf")
                .withCopyFileToContainer(fichierDeLInterface("entetes-securite.conf"), "/etc/nginx/entetes-securite.conf")
                .withCopyFileToContainer(fichierDeLInterface("amont-api.conf"), "/etc/nginx/amont-api.conf")
                .withCopyFileToContainer(fichierDeLInterface("politique-contenu.conf"),
                        "/etc/nginx/politique-contenu.conf")
                .withCopyToContainer(Transferable.of("<!doctype html><title>Télésoin</title>"),
                        "/usr/share/nginx/html/index.html")
                .waitingFor(Wait.forLogMessage(".*start worker process.*", 1).withStartupTimeout(DEMARRAGE));
        relais = new GenericContainer<>(IMAGE_NGINX).withNetwork(reseau).withNetworkAliases("relais")
                .withCopyFileToContainer(
                        MountableFile.forHostPath(BacASableDHebergement.outil("tls/relais-tls.conf.template")),
                        "/etc/nginx/templates/default.conf.template")
                .withCopyToContainer(Transferable.of(certificats.certificat(), 0644), "/certificats/public.crt")
                .withCopyToContainer(Transferable.of(certificats.cle(), 0644), "/certificats/private.key")
                .withCopyToContainer(Transferable.of(certificats.autorite(), 0644), "/certificats/ca.crt")
                .withEnv("TELESOIN_TLS_PORT_ECOUTE", "8443")
                .withEnv("TELESOIN_TLS_MEDIA_AMONT", "https://media:7443")
                .withEnv("TELESOIN_TLS_AMONT", "http://ui:8080")
                .withEnv("TELESOIN_TLS_HOTE_PUBLIC", HOTE_PUBLIC)
                .withEnv("TELESOIN_TLS_PORT_PUBLIC", PORT_PUBLIC)
                .withEnv("TELESOIN_TLS_RESOLVEUR", "127.0.0.11")
                .withExposedPorts(8443, 8080)
                // Une poignée de main TLS réussie, pas seulement « start worker process » au journal : sous charge, la
                // première requête trouvait encore le port sans le relais prêt, et la réponse revenait en clair.
                .waitingFor(Wait.forHttps("/").forPort(8443).allowInsecure().forStatusCodeMatching(code -> code < 600)
                        .withStartupTimeout(DEMARRAGE));
        api.start();
        ui.start();
        relais.start();
        client = HttpClient.newBuilder().sslContext(certificats.contexteDeConfiance())
                .followRedirects(HttpClient.Redirect.NEVER).connectTimeout(Duration.ofMinutes(1)).build();
    }

    @AfterAll
    void arreter() {
        for (GenericContainer<?> conteneur : new GenericContainer<?>[] {relais, ui, api, outillage}) {
            if (conteneur != null) {
                conteneur.stop();
            }
        }
        if (reseau != null) {
            reseau.close();
        }
    }

    @ParameterizedTest(name = "{0} est refusé par le serveur")
    @ValueSource(strings = {"-tls1", "-tls1_1"})
    @DisplayName("TLS 1.0 et 1.1, proposés par le client, sont refusés par une alerte du serveur")
    void protocolesInterdits(String protocole) throws Exception {
        String sortie = sonder(protocole, "-cipher", "DEFAULT:@SECLEVEL=0");

        assertThat(sortie).contains("alert protocol version").doesNotContain("CONNECTION ESTABLISHED");
    }

    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"ECDHE-ECDSA-AES128-GCM-SHA256", "ECDHE-ECDSA-AES256-GCM-SHA384",
        "ECDHE-ECDSA-CHACHA20-POLY1305"})
    @DisplayName("TLS 1.2 s'établit avec les suites à confidentialité persistante et chiffrement authentifié")
    void tls12AvecSuitesRobustes(String suite) throws Exception {
        String sortie = sonder("-tls1_2", "-cipher", suite);

        assertThat(sortie).contains("CONNECTION ESTABLISHED").contains("Protocol version: TLSv1.2")
                .contains("Ciphersuite: " + suite);
    }

    /**
     * Le certificat est ECDSA : une suite à échange de clés RSA échouerait de toute façon, sans rien prouver. Seules
     * des suites ECDHE-ECDSA, que ce certificat pourrait servir, éprouvent la liste des suites admises.
     */
    @ParameterizedTest(name = "{0} est refusée")
    @ValueSource(strings = {"ECDHE-ECDSA-AES128-SHA", "ECDHE-ECDSA-AES256-SHA", "ECDHE-ECDSA-AES128-SHA256",
        "ECDHE-ECDSA-AES256-SHA384"})
    @DisplayName("les suites CBC de TLS 1.2, que le certificat pourrait servir, sont refusées")
    void suitesFaiblesRefusees(String suite) throws Exception {
        String sortie = sonder("-tls1_2", "-cipher", suite + ":@SECLEVEL=0");

        assertThat(sortie).contains("alert handshake failure").doesNotContain("CONNECTION ESTABLISHED");
    }

    @Test
    @DisplayName("TLS 1.3 s'établit, certificat vérifié contre l'autorité d'essai")
    void tls13() throws Exception {
        String sortie = sonder("-tls1_3");

        assertThat(sortie).contains("CONNECTION ESTABLISHED").contains("Protocol version: TLSv1.3")
                .contains("Verification: OK");
    }

    @Test
    @DisplayName("HSTS de deux ans, sous-domaines compris, et en-têtes de sécurité de l'interface conservés")
    void hstsEtEntetesDeSecurite() throws Exception {
        HttpResponse<String> reponse = obtenir("/");

        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.headers().firstValue("strict-transport-security"))
                .hasValue("max-age=63072000; includeSubDomains");
        assertThat(reponse.headers().firstValue("x-content-type-options")).hasValue("nosniff");
        assertThat(reponse.headers().firstValue("x-frame-options")).hasValue("DENY");
        assertThat(reponse.headers().firstValue("content-security-policy")).hasValueSatisfying(politique ->
                assertThat(politique).contains("default-src 'self'").contains("frame-ancestors 'none'"));
        assertThat(reponse.headers().firstValue("server")).hasValue("nginx");
    }

    @Test
    @DisplayName("les en-têtes de certificat client et de provenance forgés par le client n'atteignent pas l'API")
    void entetesForgesEffaces() throws Exception {
        HttpResponse<String> reponse = obtenir("/api/session", EN_TETES_FORGES);

        assertThat(reponse.statusCode()).isEqualTo(200);
        assertThat(reponse.headers().firstValue("strict-transport-security")).isPresent();
        assertThat(reponse.body())
                .contains("proto=https\n", "port=" + PORT_PUBLIC + "\n", "x-client-cert=\n", "x-ssl-client-cert=\n",
                        "x-ssl-client-verify=\n", "x-forwarded-client-cert=\n")
                .doesNotContain("forge", "10.6.6.6", "SUCCESS");
    }

    @Test
    @DisplayName("le temps réel (/ws/) reçoit le schéma et le port publics, sans quoi sa poignée de main est refusée")
    void tempsReelDerriereLeRelais() throws Exception {
        HttpResponse<String> reponse = obtenir("/ws/messagerie", EN_TETES_FORGES);

        assertThat(reponse.body()).contains("proto=https\n", "port=" + PORT_PUBLIC + "\n",
                "hote=localhost:" + relais.getMappedPort(8443) + "\n", "x-client-cert=\n").doesNotContain("forge");
    }

    @Test
    @DisplayName("HTTP redirige vers HTTPS sur l'hôte public configuré, jamais vers l'hôte que le client annonce")
    void redirectionVersHttps() throws IOException {
        String reponse = requeteEnClair("GET /dossier/42?onglet=notes HTTP/1.1\r\nHost: malveillant.example\r\n"
                + "Connection: close\r\n\r\n");

        assertThat(reponse).startsWith("HTTP/1.1 301")
                .contains("Location: https://" + HOTE_PUBLIC + "/dossier/42?onglet=notes")
                .doesNotContain("malveillant");
    }

    private String sonder(String... options) throws Exception {
        List<String> commande = new ArrayList<>(List.of("openssl", "s_client", "-connect", "relais:8443",
                "-servername", "relais", "-brief", "-CAfile", "/tmp/certificats/ca.crt"));
        commande.addAll(List.of(options));
        ExecResult resultat = outillage.execInContainer(commande.toArray(String[]::new));
        return resultat.getStdout() + resultat.getStderr();
    }

    private HttpResponse<String> obtenir(String chemin, String... entetes) throws Exception {
        HttpRequest.Builder requete = HttpRequest.newBuilder(
                URI.create("https://localhost:" + relais.getMappedPort(8443) + chemin)).timeout(Duration.ofMinutes(1));
        if (entetes.length > 0) {
            requete.headers(entetes);
        }
        return client.send(requete.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String requeteEnClair(String requete) throws IOException {
        try (Socket prise = new Socket(relais.getHost(), relais.getMappedPort(8080))) {
            prise.setSoTimeout((int) Duration.ofMinutes(1).toMillis());
            OutputStream sortie = prise.getOutputStream();
            sortie.write(requete.getBytes(StandardCharsets.US_ASCII));
            sortie.flush();
            InputStream entree = prise.getInputStream();
            return new String(entree.readAllBytes(), StandardCharsets.US_ASCII);
        }
    }

    private static MountableFile fichierDeLInterface(String fichier) {
        return MountableFile.forHostPath(BacASableDHebergement.interfaceUtilisateur(fichier));
    }
}
