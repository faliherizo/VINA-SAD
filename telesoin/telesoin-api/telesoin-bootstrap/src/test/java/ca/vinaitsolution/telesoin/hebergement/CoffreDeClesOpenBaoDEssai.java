package ca.vinaitsolution.telesoin.hebergement;

import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.DEMARRAGE;

import ca.vinaitsolution.telesoin.ConfigurationDesCles;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.CertificatsDEssai;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.UUID;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.MountableFile;

/**
 * Le coffre de clés OpenBao du profil « auto-heberge » (ADR-0161), tel que la pile le démarre : la même image, la même
 * configuration ({@code outils/cles/cles.hcl} : Raft, TLS sous l'autorité d'essai), le même script de démarrage et la
 * même initialisation unique ({@code initialiser-le-coffre-de-cles.sh}), qui inscrit l'identité AppRole de l'API.
 * L'adaptateur est celui que la configuration de l'application construit, joint en TLS, nom du serveur vérifié.
 */
final class CoffreDeClesOpenBaoDEssai implements AutoCloseable {

    static final String IMAGE = "openbao/openbao:2.7.2";

    private final Network reseau = Network.newNetwork();
    private final GenericContainer<?> outillage;
    private final GenericContainer<?> coffre;
    private final Path autorite;
    private final String roleId = UUID.randomUUID().toString();
    private final String secretId = UUID.randomUUID().toString();
    private final String initialisation;

    @SuppressWarnings("resource") // arrêtés par close()
    CoffreDeClesOpenBaoDEssai() throws Exception {
        outillage = BacASableDHebergement.outillage(reseau);
        outillage.start();
        CertificatsDEssai certificats = BacASableDHebergement.certificats(outillage, "cles");
        autorite = Files.createTempFile("autorite-d-essai", ".crt");
        Files.write(autorite, certificats.autorite());
        coffre = new GenericContainer<>(IMAGE)
                .withNetwork(reseau).withNetworkAliases("cles")
                .withCreateContainerCmdModifier(commande -> commande.withUser("openbao")
                        .withEntrypoint("sh", "/outils-cles/demarrer-le-coffre-de-cles.sh"))
                .withEnv("BAO_ADDR", "https://127.0.0.1:8200").withEnv("BAO_CACERT", "/certificats/ca.crt")
                .withEnv("HOME", "/tmp")
                .withEnv("TELESOIN_CLES_OPENBAO_ROLE_ID", roleId).withEnv("TELESOIN_CLES_OPENBAO_SECRET_ID", secretId)
                .withCopyFileToContainer(outil("cles.hcl"), "/outils-cles/cles.hcl")
                .withCopyFileToContainer(outil("demarrer-le-coffre-de-cles.sh"), "/outils-cles/demarrer-le-coffre-de-cles.sh")
                .withCopyFileToContainer(outil("initialiser-le-coffre-de-cles.sh"),
                        "/outils-cles/initialiser-le-coffre-de-cles.sh")
                .withCopyFileToContainer(outil("politique-telesoin-api.hcl"), "/outils-cles/politique-telesoin-api.hcl")
                .withCopyToContainer(Transferable.of(certificats.autorite(), 0644), "/certificats/ca.crt")
                .withCopyToContainer(Transferable.of(certificats.certificat(), 0644), "/certificats/public.crt")
                .withCopyToContainer(Transferable.of(certificats.cle(), 0644), "/certificats/private.key")
                .withExposedPorts(8200)
                .waitingFor(Wait.forListeningPort().withStartupTimeout(DEMARRAGE));
        coffre.start();
        ExecResult resultat = coffre.execInContainer("sh", "/outils-cles/initialiser-le-coffre-de-cles.sh");
        if (resultat.getExitCode() != 0) {
            throw new IllegalStateException("initialisation du coffre refusée : " + resultat.getStderr());
        }
        initialisation = resultat.getStdout();
    }

    private static MountableFile outil(String fichier) {
        return MountableFile.forHostPath(BacASableDHebergement.outil("cles/" + fichier), 0644);
    }

    /** Le résultat de l'initialisation unique : la part de descellement et le jeton racine, révoqué. */
    String initialisation() {
        return initialisation;
    }

    GenericContainer<?> conteneur() {
        return coffre;
    }

    /** Le service de clés que la configuration de l'application construit, contre ce coffre, coffre obligatoire. */
    ServiceDeCles service() {
        return service(secretId);
    }

    ServiceDeCles service(String secret) {
        return new ConfigurationDesCles().serviceDeCles(new ConfigurationDesCles.ReglagesDesCles("openbao", "", false,
                true, new ConfigurationDesCles.OpenBao("https://localhost:" + coffre.getMappedPort(8200),
                        autorite.toString(), "transit", "approle", roleId, secret)), Clock.systemUTC());
    }

    @Override
    public void close() throws Exception {
        for (GenericContainer<?> conteneur : new GenericContainer<?>[] {coffre, outillage}) {
            if (conteneur != null) {
                conteneur.stop();
            }
        }
        reseau.close();
        Files.deleteIfExists(autorite);
    }
}
