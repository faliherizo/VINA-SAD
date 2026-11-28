package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.ConfigurationDeLEntrepotDeDocuments.ReglagesDesDocuments;
import ca.vinaitsolution.telesoin.ConfigurationDeLEntrepotDeDocuments.StockageS3;
import ca.vinaitsolution.telesoin.infrastructure.documents.EntrepotDeDocumentsAzureBlob;
import ca.vinaitsolution.telesoin.infrastructure.documents.EntrepotDeDocumentsIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.documents.EntrepotDeDocumentsInjoignable;
import java.io.IOException;
import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * Choix de l'entrepôt de documents par configuration (ADR-0061, ADR-0161) : aucun, Azure Blob (compte réel par
 * identité gérée, ou bac à sable Azurite), ou S3 compatible — indisponible sans réglage, démarrage refusé, propriété
 * nommée, quand l'entrepôt est obligatoire ou le réglage partiel. Le dialogue avec MinIO lui-même, seau vérifié au
 * démarrage compris, est éprouvé par {@code EntrepotDeDocumentsSurMinioTest}.
 */
@DisplayName("Choix de l'entrepôt de documents (ADR-0061, ADR-0161)")
class ConfigurationDeLEntrepotDeDocumentsTest {

    private static final Clock HORLOGE = Clock.systemUTC();
    private static final StockageS3 SANS_S3 = new StockageS3("", "telesoin-documents", "ca-central-1", "", "", "");

    @TempDir
    Path dossier;

    private final ConfigurationDeLEntrepotDeDocuments configuration = new ConfigurationDeLEntrepotDeDocuments();

    private static ReglagesDesDocuments azure(String entrepot, boolean bacASable, boolean obligatoire) {
        return new ReglagesDesDocuments("azure", entrepot, bacASable, obligatoire, SANS_S3);
    }

    private static ReglagesDesDocuments s3(StockageS3 stockage, boolean obligatoire) {
        return new ReglagesDesDocuments("s3", "", false, obligatoire, stockage);
    }

    private StockageS3 s3Complet(String adresse) throws IOException {
        Path autorite = dossier.resolve("ca.crt");
        Files.writeString(autorite, AutoriteDEssai.PEM);
        return new StockageS3(adresse, "telesoin-documents", "ca-central-1", "documents", "secret",
                autorite.toString());
    }

    @Test
    @DisplayName("sans adresse, indisponible; avec une adresse, Azure Blob, réel ou bac à sable; Azure par défaut")
    void entrepot() {
        assertThat(configuration.entrepotDeDocuments(azure("", false, false), HORLOGE))
                .isInstanceOf(EntrepotDeDocumentsIndisponible.class);
        assertThat(configuration.entrepotDeDocuments(azure(null, true, false), HORLOGE))
                .isInstanceOf(EntrepotDeDocumentsIndisponible.class);
        assertThat(configuration.entrepotDeDocuments(azure("https://telesoincn.blob.core.windows.net", false, true),
                HORLOGE)).isInstanceOf(EntrepotDeDocumentsAzureBlob.class);
        assertThat(configuration.entrepotDeDocuments(azure("http://localhost:10000/devstoreaccount1", true, false),
                HORLOGE)).isInstanceOf(EntrepotDeDocumentsAzureBlob.class);
        assertThat(configuration.entrepotDeDocuments(new ReglagesDesDocuments(null, "", false, false, SANS_S3),
                HORLOGE)).isInstanceOf(EntrepotDeDocumentsIndisponible.class);
        assertThat(configuration.entrepotDeDocuments(s3(SANS_S3, false), HORLOGE))
                .isInstanceOf(EntrepotDeDocumentsIndisponible.class);
    }

    @Test
    @DisplayName("entrepôt obligatoire (profil prod) et Azure sans adresse : démarrage refusé, propriété nommée")
    void azureObligatoire() {
        assertThatThrownBy(() -> configuration.entrepotDeDocuments(azure(" ", false, true), HORLOGE))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("telesoin.documents.entrepot")
                .hasMessageContaining("TELESOIN_ENTREPOT_DE_DOCUMENTS");
    }

    @Test
    @DisplayName("un fournisseur inconnu est refusé au démarrage, en disant lesquels sont admis")
    void fournisseurInconnu() {
        assertThatThrownBy(() -> configuration.entrepotDeDocuments(new ReglagesDesDocuments("gcs", "", false, false,
                SANS_S3), HORLOGE)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.documents.fournisseur").hasMessageContaining("« s3 »");
    }

    @ParameterizedTest(name = "{0} manquant")
    @CsvSource({
        "telesoin.documents.s3.adresse,TELESOIN_DOCUMENTS_S3_ADRESSE",
        "telesoin.documents.s3.autorite,TELESOIN_DOCUMENTS_S3_AUTORITE",
        "telesoin.documents.s3.seau,TELESOIN_DOCUMENTS_S3_SEAU",
        "telesoin.documents.s3.region,TELESOIN_DOCUMENTS_S3_REGION",
        "telesoin.documents.s3.cle,TELESOIN_DOCUMENTS_S3_CLE",
        "telesoin.documents.s3.secret,TELESOIN_DOCUMENTS_S3_SECRET"})
    @DisplayName("S3 incomplet : démarrage refusé en nommant la propriété et sa variable")
    void s3Incomplet(String propriete, String variable) throws IOException {
        StockageS3 c = s3Complet("https://documents:9000");
        StockageS3 incomplet = switch (propriete) {
            case "telesoin.documents.s3.adresse" -> new StockageS3("", c.seau(), c.region(), c.cle(), c.secret(),
                    c.autorite());
            case "telesoin.documents.s3.autorite" -> new StockageS3(c.adresse(), c.seau(), c.region(), c.cle(),
                    c.secret(), null);
            case "telesoin.documents.s3.seau" -> new StockageS3(c.adresse(), " ", c.region(), c.cle(), c.secret(),
                    c.autorite());
            case "telesoin.documents.s3.region" -> new StockageS3(c.adresse(), c.seau(), "", c.cle(), c.secret(),
                    c.autorite());
            case "telesoin.documents.s3.cle" -> new StockageS3(c.adresse(), c.seau(), c.region(), "", c.secret(),
                    c.autorite());
            default -> new StockageS3(c.adresse(), c.seau(), c.region(), c.cle(), "", c.autorite());
        };

        assertThatThrownBy(() -> configuration.entrepotDeDocuments(s3(incomplet, false), HORLOGE))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("« s3 »")
                .hasMessageContaining(propriete).hasMessageContaining(variable);
    }

    @Test
    @DisplayName("S3 obligatoire sans aucun réglage : refusé, la première propriété manquante nommée")
    void s3Obligatoire() {
        assertThatThrownBy(() -> configuration.entrepotDeDocuments(s3(SANS_S3, true), HORLOGE))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("telesoin.documents.s3.adresse");
    }

    @Test
    @DisplayName("S3 en clair (http) est refusé : un lien interne se joint en TLS (Devis 16.9)")
    void s3EnClair() throws IOException {
        StockageS3 enClair = s3Complet("http://documents:9000");

        assertThatThrownBy(() -> configuration.entrepotDeDocuments(s3(enClair, true), HORLOGE))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("https://");
    }

    @Test
    @DisplayName("S3 complet mais stockage injoignable : le seau ne se vérifie pas, le démarrage est refusé")
    void s3Injoignable() throws IOException {
        int portFerme;
        try (ServerSocket libre = new ServerSocket(0)) {
            portFerme = libre.getLocalPort();
        }
        StockageS3 injoignable = s3Complet("https://localhost:" + portFerme);

        assertThatThrownBy(() -> configuration.entrepotDeDocuments(new ReglagesDesDocuments(" S3 ", "", false, true,
                injoignable), HORLOGE)).isInstanceOf(EntrepotDeDocumentsInjoignable.class)
                .hasMessageContaining("ne répond pas");
    }

    @Test
    @DisplayName("les réglages S3 ne disent jamais le secret du compte d'accès")
    void reglagesSansSecret() {
        assertThat(new StockageS3("https://documents:9000", "seau", "ca-central-1", "cle", "secret-x", "/ca.crt"))
                .hasToString("StockageS3[https://documents:9000, seau, ca-central-1]");
    }
}
