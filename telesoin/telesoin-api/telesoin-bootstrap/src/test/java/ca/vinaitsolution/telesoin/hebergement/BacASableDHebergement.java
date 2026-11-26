package ca.vinaitsolution.telesoin.hebergement;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Duration;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.ImageFromDockerfile;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.MountableFile;

/**
 * Socle des essais d'hébergement (ADR-0107) : les images construites depuis {@code telesoin/outils} — celles que la
 * pile Docker emploie — et les certificats d'essai, produits par le script livré, jamais versionnés.
 *
 * <p>Les délais sont généreux : la machine d'intégration est partagée, et un conteneur peut y mettre plusieurs minutes
 * à démarrer. Un délai trop court ferait échouer l'essai sans rien dire de ce qu'il éprouve.
 */
final class BacASableDHebergement {

    static final Duration DEMARRAGE = Duration.ofMinutes(10);
    static final String IMAGE_NGINX = "nginxinc/nginx-unprivileged:1.29-alpine";
    static final String IMAGE_COFFRE =
            "cgr.dev/chainguard/minio@sha256:9f0aab4471ebb181be3cfabea21b719303ec583cd9abdb7779f9e53032b844f7";

    private static final Path OUTILS = Path.of("../../outils");
    private static final Path INTERFACE = Path.of("../../telesoin-ui");

    private static ImageFromDockerfile base;
    private static ImageFromDockerfile outillage;

    private BacASableDHebergement() {
    }

    /** PostgreSQL 16 augmenté de pgBackRest : la base de la pile, construite une fois par exécution. */
    static synchronized ImageFromDockerfile imageDeLaBase() {
        if (base == null) {
            base = construire("base");
        }
        return base;
    }

    /** Client objet et OpenSSL : préparation du coffre, preuve d'immuabilité, certificats, sondes TLS. */
    static synchronized ImageFromDockerfile imageDOutillage() {
        if (outillage == null) {
            outillage = construire("outillage");
        }
        return outillage;
    }

    static Path interfaceUtilisateur(String fichier) {
        return INTERFACE.resolve(fichier);
    }

    static Path outil(String fichier) {
        return OUTILS.resolve(fichier);
    }

    private static ImageFromDockerfile construire(String cible) {
        return new ImageFromDockerfile("telesoin-hebergement-" + cible + "-essai", false)
                .withFileFromPath(".", OUTILS)
                .withDockerfilePath("sauvegarde/Dockerfile")
                .withTarget(cible);
    }

    /** Un conteneur d'outillage qui attend les commandes de l'essai. */
    @SuppressWarnings("resource") // arrêté par l'appelant
    static GenericContainer<?> outillage(Network reseau) {
        return new GenericContainer<>(imageDOutillage())
                .withNetwork(reseau)
                .withCommand("sleep", "3600")
                .waitingFor(Wait.forSuccessfulCommand("true").withStartupTimeout(DEMARRAGE));
    }

    /**
     * Produit les certificats d'essai par {@code generer-certificats-d-essai.sh}, dans le conteneur d'outillage, et
     * les rend en mémoire : rien n'est écrit sur le poste.
     */
    static CertificatsDEssai certificats(GenericContainer<?> outillage, String... noms) throws Exception {
        return certificats(outillage, false, noms);
    }

    /**
     * Comme {@link #certificats(GenericContainer, String...)}; {@code nomsExacts} : le certificat ne couvre que les
     * noms donnés, sans « localhost » — pour éprouver la vérification du nom par le client (ADR-0131).
     */
    static CertificatsDEssai certificats(GenericContainer<?> outillage, boolean nomsExacts, String... noms)
            throws Exception {
        java.util.List<String> commande = new java.util.ArrayList<>(java.util.List.of("env",
                "TELESOIN_CERTIFICATS_NOMS_EXACTS=" + (nomsExacts ? "1" : "0"),
                "generer-certificats-d-essai.sh", "/tmp/certificats"));
        commande.addAll(java.util.List.of(noms));
        var resultat = outillage.execInContainer(commande.toArray(String[]::new));
        if (resultat.getExitCode() != 0) {
            throw new IllegalStateException("certificats d'essai non produits : " + resultat.getStderr());
        }
        return new CertificatsDEssai(lire(outillage, "ca.crt"), lire(outillage, "public.crt"),
                lire(outillage, "private.key"));
    }

    /**
     * Le relais TLS livré d'un service interne ({@code outils/tls/relais-tls-de-service.*}, ADR-0131), dans l'espace
     * réseau du service : il ouvre {@code port} en TLS et relaie vers {@code amont} sur la boucle locale. Les ports
     * publiés se déclarent donc sur le conteneur du service.
     */
    @SuppressWarnings("resource") // arrêté par l'appelant
    static GenericContainer<?> relaisTlsDeService(GenericContainer<?> service, CertificatsDEssai certificats, int port,
                                                  int amont) {
        return new GenericContainer<>(IMAGE_NGINX)
                .withNetworkMode("container:" + service.getContainerId())
                .withCopyFileToContainer(MountableFile.forHostPath(outil("tls/relais-tls-de-service.nginx.conf")),
                        "/etc/nginx/nginx.conf")
                .withCopyFileToContainer(
                        MountableFile.forHostPath(outil("tls/relais-tls-de-service.conf.stream-template")),
                        "/etc/nginx/templates/service-" + port + ".conf.stream-template")
                .withCopyToContainer(Transferable.of(certificats.certificat(), 0644), "/certificats/public.crt")
                .withCopyToContainer(Transferable.of(certificats.cle(), 0644), "/certificats/private.key")
                .withEnv("TELESOIN_TLS_SERVICE_PORT", String.valueOf(port))
                .withEnv("TELESOIN_TLS_SERVICE_AMONT", String.valueOf(amont))
                .waitingFor(Wait.forLogMessage(".*start worker process.*", 1).withStartupTimeout(DEMARRAGE));
    }

    private static byte[] lire(GenericContainer<?> outillage, String fichier) {
        return outillage.copyFileFromContainer("/tmp/certificats/" + fichier, flux -> flux.readAllBytes());
    }

    /** Certificats d'essai en mémoire : autorité, certificat du serveur et sa clé. */
    record CertificatsDEssai(byte[] autorite, byte[] certificat, byte[] cle) {

        /** Un contexte TLS qui ne fait confiance qu'à l'autorité d'essai. */
        SSLContext contexteDeConfiance() throws Exception {
            KeyStore magasin = KeyStore.getInstance(KeyStore.getDefaultType());
            magasin.load(null, null);
            magasin.setCertificateEntry("autorite-d-essai", CertificateFactory.getInstance("X.509")
                    .generateCertificate(new ByteArrayInputStream(autorite)));
            TrustManagerFactory confiance = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            confiance.init(magasin);
            SSLContext contexte = SSLContext.getInstance("TLS");
            contexte.init(null, confiance.getTrustManagers(), null);
            return contexte;
        }
    }
}
