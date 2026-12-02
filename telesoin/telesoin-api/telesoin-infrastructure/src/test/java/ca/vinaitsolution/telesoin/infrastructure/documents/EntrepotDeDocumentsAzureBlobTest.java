package ca.vinaitsolution.telesoin.infrastructure.documents;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.piecejointe.ContratDeLEntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import com.azure.storage.blob.BlobServiceClientBuilder;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Adaptateur Azure Blob Storage contre son bac à sable : l'émulateur Azurite de Microsoft en conteneur, qui parle
 * l'API Blob (conteneurs, objets, préfixes, suppression). Même contrat que le double en mémoire (ADR-0061). Le compte
 * de stockage réel reste à fixer avec l'organisme (QR-19).
 */
@EssaiDIntegration
@DisplayName("Entrepôt de documents Azure Blob, sur le bac à sable Azurite — contrat du port (ADR-0061)")
class EntrepotDeDocumentsAzureBlobTest extends ContratDeLEntrepotDeDocuments {

    private static GenericContainer<?> azurite;
    private static EntrepotDeDocumentsAzureBlob entrepot;
    private static final AtomicInteger COMPTEUR = new AtomicInteger();

    @BeforeAll
    static void demarrer() {
        azurite = new GenericContainer<>(DockerImageName.parse("mcr.microsoft.com/azure-storage/azurite:3.33.0"))
                .withCommand("azurite-blob", "--blobHost", "0.0.0.0", "--skipApiVersionCheck", "--loose")
                .withExposedPorts(10000);
        azurite.start();
        entrepot = new EntrepotDeDocumentsAzureBlob(new BlobServiceClientBuilder()
                .connectionString(BacASableAzurite.chaineDeConnexion("http://" + azurite.getHost() + ":"
                        + azurite.getMappedPort(10000) + "/" + BacASableAzurite.COMPTE))
                .buildClient());
    }

    @AfterAll
    static void arreter() {
        azurite.stop();
    }

    @Override
    protected EntrepotDeDocuments entrepot() {
        return entrepot;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-BLOB" + COMPTEUR.incrementAndGet());
    }

    @Test
    @DisplayName("le conteneur d'un établissement ne garde que minuscules, chiffres et traits d'union simples")
    void conteneur() {
        assertThat(EntrepotDeDocumentsAzureBlob.conteneur(new IdentifiantEtablissement("SQ-CN"))).isEqualTo("telesoin-sq-cn");
        assertThat(EntrepotDeDocumentsAzureBlob.conteneur(new IdentifiantEtablissement("A__B.c-"))).isEqualTo("telesoin-a-b-c");
    }
}
