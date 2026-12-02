package ca.vinaitsolution.telesoin.hebergement;

import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.DEMARRAGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.ConfigurationDeLEntrepotDeDocuments;
import ca.vinaitsolution.telesoin.application.piecejointe.ContratDeLEntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.CertificatsDEssai;
import ca.vinaitsolution.telesoin.infrastructure.documents.EntrepotDeDocumentsInjoignable;
import ca.vinaitsolution.telesoin.infrastructure.documents.EntrepotDeDocumentsS3;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * L'entrepôt des documents sur un MinIO réel (ADR-0061, ADR-0161), préparé par le script livré
 * ({@code preparer-l-entrepot-des-documents.sh} : seau sans versions, compte d'accès limité) et joint en TLS sous
 * l'autorité d'essai par l'adaptateur que la configuration de l'application construit — seau vérifié au démarrage.
 * Même contrat du port que le double en mémoire et l'adaptateur Azure Blob sur Azurite (LSP, erreurs comprises).
 */
@EssaiDIntegration
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Entrepôt de documents sur MinIO, en TLS sous un compte limité — contrat du port (ADR-0061, ADR-0161)")
class EntrepotDeDocumentsSurMinioTest extends ContratDeLEntrepotDeDocuments {

    private static final String SEAU = "telesoin-documents";
    private static final String RACINE = "racine";
    private static final String RACINE_SECRET = "racine-secret-essai";
    private static final String CLE = "telesoin-api";
    private static final String SECRET = "telesoin-api-secret-essai";
    private static final AtomicInteger COMPTEUR = new AtomicInteger();

    private Network reseau;
    private GenericContainer<?> outillage;
    private GenericContainer<?> documents;
    private Path autorite;
    private EntrepotDeDocuments entrepot;

    @BeforeAll
    @SuppressWarnings("resource") // arrêtés en fin de classe
    void demarrer() throws Exception {
        reseau = Network.newNetwork();
        outillage = BacASableDHebergement.outillage(reseau);
        outillage.start();
        CertificatsDEssai certificats = BacASableDHebergement.certificats(outillage, "documents");
        autorite = Files.createTempFile("autorite-d-essai", ".crt");
        Files.write(autorite, certificats.autorite());
        documents = new GenericContainer<>(BacASableDHebergement.IMAGE_COFFRE)
                .withNetwork(reseau).withNetworkAliases("documents")
                .withEnv("MINIO_ROOT_USER", RACINE).withEnv("MINIO_ROOT_PASSWORD", RACINE_SECRET)
                .withCopyToContainer(Transferable.of(certificats.certificat(), 0644), "/certificats/public.crt")
                .withCopyToContainer(Transferable.of(certificats.cle(), 0644), "/certificats/private.key")
                .withCommand("server", "/data", "--address", ":9000", "--certs-dir", "/certificats")
                .withExposedPorts(9000)
                .waitingFor(Wait.forLogMessage(".*API: https://.*", 1).withStartupTimeout(DEMARRAGE));
        documents.start();
        ExecResult preparation = preparer();
        assertThat(preparation.getExitCode()).as(preparation.getStderr()).isZero();
        assertThat(preparation.getStdout()).contains("sans versions");
        entrepot = adaptateur(SEAU, CLE, SECRET);
    }

    private ExecResult preparer() throws Exception {
        return outillage.execInContainer("env", "SSL_CERT_FILE=/tmp/certificats/ca.crt",
                "TELESOIN_DOCUMENTS_ADRESSE=https://documents:9000", "TELESOIN_DOCUMENTS_RACINE_CLE=" + RACINE,
                "TELESOIN_DOCUMENTS_RACINE_SECRET=" + RACINE_SECRET, "TELESOIN_DOCUMENTS_S3_SEAU=" + SEAU,
                "TELESOIN_DOCUMENTS_S3_CLE=" + CLE, "TELESOIN_DOCUMENTS_S3_SECRET=" + SECRET,
                "preparer-l-entrepot-des-documents.sh");
    }

    /** Le client objet, sous le compte donné, dans le conteneur d'outillage. */
    private ExecResult client(String cle, String secret, String commande) throws Exception {
        // Exportées : un préfixe « VAR=… cmd1 && cmd2 » ne vaudrait que pour la première commande.
        return outillage.execInContainer("sh", "-c", "export SSL_CERT_FILE=/tmp/certificats/ca.crt MC_HOST_d=https://"
                + cle + ":" + secret + "@documents:9000; " + commande);
    }

    private EntrepotDeDocuments adaptateur(String seau, String cle, String secret) {
        return new ConfigurationDeLEntrepotDeDocuments().entrepotDeDocuments(
                new ConfigurationDeLEntrepotDeDocuments.ReglagesDesDocuments("s3", "", false, true,
                        new ConfigurationDeLEntrepotDeDocuments.StockageS3("https://localhost:"
                                + documents.getMappedPort(9000), seau, "ca-central-1", cle, secret,
                                autorite.toString())), Clock.systemUTC());
    }

    @AfterAll
    void arreter() throws Exception {
        for (GenericContainer<?> conteneur : new GenericContainer<?>[] {documents, outillage}) {
            if (conteneur != null) {
                conteneur.stop();
            }
        }
        if (reseau != null) {
            reseau.close();
        }
        if (autorite != null) {
            Files.deleteIfExists(autorite);
        }
    }

    @Override
    protected EntrepotDeDocuments entrepot() {
        return entrepot;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-MINIO" + COMPTEUR.incrementAndGet());
    }

    @Test
    @DisplayName("la préparation se rejoue sans rien changer; le seau reste sans versions")
    void preparationRejouable() throws Exception {
        ExecResult seconde = preparer();

        assertThat(seconde.getExitCode()).as(seconde.getStderr()).isZero();
        assertThat(client(RACINE, RACINE_SECRET, "mc version info d/" + SEAU).getStdout())
                .doesNotContainIgnoringCase("versioning is enabled");
    }

    @Test
    @DisplayName("un contenu déposé ne s'écrase pas : un second dépôt sous la même pièce est refusé")
    void sansEcrasement() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantUsager louise = new IdentifiantUsager(UUID.randomUUID());
        UUID piece = UUID.randomUUID();
        entrepot.deposer(ici, louise, piece, new byte[] {1});

        assertThatThrownBy(() -> entrepot.deposer(ici, louise, piece, new byte[] {2}))
                .isInstanceOf(EntrepotDeDocumentsInjoignable.class);
        assertThat(entrepot.lire(ici, louise, piece)).containsExactly(1);
    }

    @Test
    @DisplayName("le compte de l'API ne peut ni versionner le seau, ni le supprimer, ni lire un autre seau")
    void compteLimite() throws Exception {
        assertThat(client(RACINE, RACINE_SECRET, "mc mb --ignore-existing d/autre-seau").getExitCode()).isZero();

        assertThat(client(CLE, SECRET, "mc version enable d/" + SEAU).getExitCode()).isNotZero();
        assertThat(client(CLE, SECRET, "mc rb --force d/" + SEAU).getExitCode()).isNotZero();
        assertThat(client(CLE, SECRET, "mc ls d/autre-seau").getExitCode()).isNotZero();
    }

    @Test
    @DisplayName("un seau versionné est refusé au démarrage : un effacement n'y serait pas définitif")
    void seauVersionneRefuse() throws Exception {
        assertThat(client(RACINE, RACINE_SECRET, "mc mb --ignore-existing d/seau-versionne && mc version enable "
                + "d/seau-versionne").getExitCode()).isZero();

        assertThatThrownBy(() -> adaptateur("seau-versionne", RACINE, RACINE_SECRET))
                .isInstanceOf(EntrepotDeDocumentsInjoignable.class).hasMessageContaining("versionné");
        assertThatThrownBy(() -> adaptateur("seau-absent", CLE, SECRET))
                .isInstanceOf(EntrepotDeDocumentsInjoignable.class).hasMessageContaining("introuvable ou refusé");
    }

    @Test
    @DisplayName("au repos, l'objet est rangé sous établissement/usager/pièce, avec les seuls octets déposés")
    void contenuAuRepos() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        IdentifiantUsager louise = new IdentifiantUsager(UUID.randomUUID());
        UUID piece = UUID.randomUUID();
        entrepot.deposer(ici, louise, piece, new byte[] {42, 43});

        String prefixe = ("telesoin-" + ici.code().toLowerCase().replaceAll("[^a-z0-9]+", "-")) + "/";
        ExecResult objet = client(RACINE, RACINE_SECRET, "mc stat --json d/" + SEAU + "/" + prefixe
                + louise.valeur() + "/" + piece + " | jq -e '.size == 2'");
        assertThat(objet.getExitCode()).as(objet.getStdout() + objet.getStderr()).isZero();
    }

    @Test
    @DisplayName("la configuration de l'application construit bien l'adaptateur S3 compatible")
    void adaptateurS3() {
        assertThat(entrepot).isInstanceOf(EntrepotDeDocumentsS3.class);
    }
}
