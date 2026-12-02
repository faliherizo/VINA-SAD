package ca.vinaitsolution.telesoin.infrastructure.journal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.journal.ContratDuCoffreDesAncrages;
import ca.vinaitsolution.telesoin.domain.journal.AncrageDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncrages;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.NatureDAncrage;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.documents.BacASableAzurite;
import com.azure.core.util.BinaryData;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.azure.storage.common.policy.RequestRetryOptions;
import com.azure.storage.common.policy.RetryPolicyType;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Coffre Azure Blob des témoins contre l'émulateur Azurite (ADR-0134) : le contrat du port, le refus d'écraser, la
 * relecture, et la garde de production, qui refuse ce conteneur faute d'immuabilité au niveau de la version.
 *
 * <p>Ce qu'Azurite applique réellement (constaté sur 3.33.0) : la condition {@code If-None-Match: *} (409 sur un objet
 * présent), les préfixes, la suppression. Ce qu'il n'applique pas : la propriété d'immuabilité du conteneur (absente),
 * la politique de l'objet (ignorée au dépôt, 500 à la pose), les versions (aucun identifiant de version; un objet
 * supprimé disparaît). Ces trois-là ne s'éprouvent que sur Azure réel (⛔, ADR-0134).
 */
@EssaiDIntegration
@DisplayName("Coffre des témoins Azure Blob, sur le bac à sable Azurite — contrat du port (Devis 16.14, ADR-0134)")
class CoffreDesAncragesAzureBlobSurAzuriteTest extends ContratDuCoffreDesAncrages {

    private static final String CONTENEUR = "telesoin-temoins-du-journal";
    private static final AtomicInteger COMPTEUR = new AtomicInteger();
    private static GenericContainer<?> azurite;
    private static BlobServiceClient service;
    private static CoffreDesAncragesAzureBlob coffre;

    @BeforeAll
    @SuppressWarnings("resource") // arrêté en fin de classe
    static void demarrer() {
        azurite = new GenericContainer<>(DockerImageName.parse("mcr.microsoft.com/azure-storage/azurite:3.33.0"))
                .withCommand("azurite-blob", "--blobHost", "0.0.0.0", "--skipApiVersionCheck", "--loose")
                .withExposedPorts(10000);
        azurite.start();
        service = client("http://" + azurite.getHost() + ":" + azurite.getMappedPort(10000));
        service.getBlobContainerClient(CONTENEUR).create();
        coffre = new CoffreDesAncragesAzureBlob(service.getBlobContainerClient(CONTENEUR),
                new ImmuabiliteNonExigeeAzurite());
    }

    @AfterAll
    static void arreter() {
        azurite.stop();
    }

    private static BlobServiceClient client(String hote) {
        return new BlobServiceClientBuilder()
                .connectionString(BacASableAzurite.chaineDeConnexion(hote + "/" + BacASableAzurite.COMPTE))
                .retryOptions(new RequestRetryOptions(RetryPolicyType.FIXED, 1, 5, null, null, null))
                .buildClient();
    }

    @Override
    protected CoffreDesAncrages coffre() {
        return coffre;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("AZ-" + COMPTEUR.incrementAndGet());
    }

    private static AncrageDuJournal temoin(IdentifiantEtablissement etablissement, long rang) {
        return new AncrageDuJournal(etablissement, NatureDAncrage.TETE, new TeteDeChaine(rang, new Empreinte("cd".repeat(32))));
    }

    @Test
    @DisplayName("la garde de production refuse le conteneur d'Azurite, sans immuabilité au niveau de la version : rien n'est déposé")
    void gardeDeProduction() {
        CoffreDesAncragesAzureBlob enProduction = new CoffreDesAncragesAzureBlob(
                service.getBlobContainerClient(CONTENEUR), new ImmuabiliteVerrouilleeAzure(Duration.ofDays(366)));
        IdentifiantEtablissement ici = nouvelEtablissement();

        assertThatThrownBy(enProduction::exigerLeConteneur).isInstanceOf(CoffreDesAncragesInjoignable.class)
                .hasMessageContaining("immuabilité au niveau de la version");
        assertThatThrownBy(() -> enProduction.deposer(temoin(ici, 1))).isInstanceOf(CoffreDesAncragesInjoignable.class);
        assertThat(coffre.deposes(ici)).isEmpty();
    }

    @Test
    @DisplayName("un objet présent sous le nom d'un témoin, mais d'un autre contenu, n'est jamais réécrit")
    void jamaisDEcrasement() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        String nom = "journal/" + ici.code() + "/TETE/5-" + "cd".repeat(32);
        BlobContainerClient conteneur = service.getBlobContainerClient(CONTENEUR);
        conteneur.getBlobClient(nom).upload(BinaryData.fromString("falsifié"));

        assertThatThrownBy(() -> coffre.deposer(temoin(ici, 5))).isInstanceOf(CoffreDesAncragesInjoignable.class)
                .hasMessageContaining("autre contenu");
        assertThat(conteneur.getBlobClient(nom).downloadContent().toString()).isEqualTo("falsifié");
    }

    @Test
    @DisplayName("la relecture ignore ce qui, sous le préfixe, n'est pas un témoin")
    void objetsEtrangers() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        service.getBlobContainerClient(CONTENEUR).getBlobClient("journal/" + ici.code() + "/autre-chose")
                .upload(BinaryData.fromString("x"));
        coffre.deposer(temoin(ici, 9));

        assertThat(coffre.deposes(ici)).containsExactly(temoin(ici, 9));
    }

    @Test
    @DisplayName("un conteneur absent ou un stockage injoignable : le port le dit, rien n'est prouvé")
    void injoignable() {
        CoffreDesAncragesAzureBlob absent = new CoffreDesAncragesAzureBlob(
                service.getBlobContainerClient("conteneur-absent"), new ImmuabiliteNonExigeeAzurite());
        CoffreDesAncragesAzureBlob ferme = new CoffreDesAncragesAzureBlob(
                client("http://127.0.0.1:1").getBlobContainerClient(CONTENEUR), new ImmuabiliteNonExigeeAzurite());
        IdentifiantEtablissement ici = nouvelEtablissement();

        assertThatThrownBy(absent::exigerLeConteneur).isInstanceOf(CoffreDesAncragesInjoignable.class)
                .hasMessageContaining("statut 404");
        assertThatThrownBy(() -> absent.deposes(ici)).isInstanceOf(CoffreDesAncragesInjoignable.class)
                .hasMessageContaining("relecture");
        assertThatThrownBy(() -> ferme.deposes(ici)).isInstanceOf(CoffreDesAncragesInjoignable.class)
                .hasMessageContaining("ne répond pas");
    }
}
