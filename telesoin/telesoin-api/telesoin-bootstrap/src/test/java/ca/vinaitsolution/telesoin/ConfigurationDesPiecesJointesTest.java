package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.infrastructure.documents.EntrepotDeDocumentsAzureBlob;
import ca.vinaitsolution.telesoin.infrastructure.documents.EntrepotDeDocumentsIndisponible;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Choix de l'entrepôt de documents (ADR-0061) : aucun, compte réel par identité gérée, ou bac à sable Azurite. */
@DisplayName("Choix de l'entrepôt de documents (ADR-0061)")
class ConfigurationDesPiecesJointesTest {

    private final ConfigurationDesPiecesJointes configuration = new ConfigurationDesPiecesJointes();

    @Test
    @DisplayName("sans adresse, indisponible; avec une adresse, Azure Blob, réel ou bac à sable")
    void entrepot() {
        assertThat(configuration.entrepotDeDocuments("", false)).isInstanceOf(EntrepotDeDocumentsIndisponible.class);
        assertThat(configuration.entrepotDeDocuments(null, true)).isInstanceOf(EntrepotDeDocumentsIndisponible.class);
        assertThat(configuration.entrepotDeDocuments("https://telesoincn.blob.core.windows.net", false))
                .isInstanceOf(EntrepotDeDocumentsAzureBlob.class);
        assertThat(configuration.entrepotDeDocuments("http://localhost:10000/devstoreaccount1", true))
                .isInstanceOf(EntrepotDeDocumentsAzureBlob.class);
    }
}
