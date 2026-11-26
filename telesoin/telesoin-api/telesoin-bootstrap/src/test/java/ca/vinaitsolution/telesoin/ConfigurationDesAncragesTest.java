package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.journal.AncrerLeJournal;
import ca.vinaitsolution.telesoin.domain.journal.PeriodeDesTemoins;
import ca.vinaitsolution.telesoin.infrastructure.journal.CoffreDesAncragesAbsent;
import ca.vinaitsolution.telesoin.infrastructure.journal.CoffreDesAncragesS3;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import ca.vinaitsolution.telesoin.infrastructure.documents.BacASableAzurite;
import ca.vinaitsolution.telesoin.infrastructure.journal.CoffreDesAncragesAzureBlob;
import com.azure.storage.blob.BlobContainerClient;
import com.azure.storage.blob.BlobServiceClientBuilder;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Clock;
import java.time.Duration;
import java.time.Period;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Configuration et ordonnanceur des témoins du journal (Devis 16.14, ADR-0115)")
class ConfigurationDesAncragesTest {

    private final ConfigurationDesAncrages configuration = new ConfigurationDesAncrages();

    private static ConfigurationDesAncrages.Coffre coffre(String adresse, String cle, String autorite) {
        return coffre(adresse, cle, autorite, "s3");
    }

    private static ConfigurationDesAncrages.Coffre coffre(String adresse, String cle, String autorite, String type) {
        return new ConfigurationDesAncrages.Coffre(adresse, "seau", "ca-central-1", cle, "secret", autorite,
                Period.ofMonths(13), type, Duration.ofMinutes(15));
    }

    /** Un service Blob simulé dont le conteneur porte, ou non, l'immuabilité au niveau de la version. */
    private static BlobContainerClient conteneurSimule(HttpServer serveur, boolean immuable) {
        serveur.createContext("/", echange -> {
            echange.getResponseHeaders().add("ETag", "\"0x1\"");
            echange.getResponseHeaders().add("Last-Modified", "Thu, 26 Nov 2026 12:00:00 GMT");
            echange.getResponseHeaders().add("x-ms-immutable-storage-with-versioning-enabled", String.valueOf(immuable));
            echange.sendResponseHeaders(200, -1);
            echange.close();
        });
        serveur.start();
        return new BlobServiceClientBuilder().connectionString(BacASableAzurite.chaineDeConnexion("http://127.0.0.1:"
                + serveur.getAddress().getPort() + "/" + BacASableAzurite.COMPTE)).buildClient()
                .getBlobContainerClient("temoins");
    }

    @Test
    @DisplayName("sans adresse, aucun coffre; avec une adresse https et des secrets, le coffre S3")
    void choix() throws Exception {
        assertThat(configuration.coffreDesAncrages(coffre("", "", ""), Clock.systemUTC()))
                .isInstanceOf(CoffreDesAncragesAbsent.class);
        assertThat(configuration.coffreDesAncrages(coffre("https://coffre:9000", "cle", ""), Clock.systemUTC()))
                .isInstanceOf(CoffreDesAncragesS3.class);
    }

    @Test
    @DisplayName("un coffre en clair, ou sans clé d'accès, fait échouer le démarrage")
    void refus() {
        assertThatThrownBy(() -> configuration.coffreDesAncrages(coffre("http://coffre:9000", "cle", ""),
                Clock.systemUTC())).hasMessageContaining("TLS");
        assertThatThrownBy(() -> configuration.coffreDesAncrages(coffre("https://coffre:9000", " ", ""),
                Clock.systemUTC())).hasMessageContaining("clé d'accès");
        assertThatThrownBy(() -> configuration.coffreDesAncrages(coffre("https://coffre:9000", "cle", "/absent.crt"),
                Clock.systemUTC())).isInstanceOf(java.io.IOException.class);
    }

    @Test
    @DisplayName("un type de coffre inconnu, ou un coffre Azure Blob en clair, fait échouer le démarrage")
    void refusDuType() {
        assertThatThrownBy(() -> configuration.coffreDesAncrages(coffre("https://coffre:9000", "cle", "", "gcs"),
                Clock.systemUTC())).hasMessageContaining("« gcs »").hasMessageContaining("azure-blob");
        assertThatThrownBy(() -> configuration.coffreDesAncrages(coffre("http://compte.blob.core.windows.net", "", "",
                "azure-blob"), Clock.systemUTC())).hasMessageContaining("TLS");
    }

    @Test
    @DisplayName("un conteneur Azure Blob immuable au niveau de la version : le coffre Azure Blob est construit")
    void azureImmuable() throws IOException {
        HttpServer serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        try {
            assertThat(ConfigurationDesAncrages.coffreAzure(conteneurSimule(serveur, true), Duration.ofDays(366)))
                    .isInstanceOf(CoffreDesAncragesAzureBlob.class);
        } finally {
            serveur.stop(0);
        }
    }

    @Test
    @DisplayName("un conteneur Azure Blob sans immuabilité, ou injoignable : l'application refuse de démarrer, en le nommant")
    void azureRefuseAuDemarrage() throws IOException {
        HttpServer serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        try {
            assertThatThrownBy(() -> ConfigurationDesAncrages.coffreAzure(conteneurSimule(serveur, false),
                    Duration.ofDays(366))).isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("Démarrage refusé").hasMessageContaining("immuabilité au niveau de la version")
                    .hasCauseInstanceOf(CoffreDesAncragesInjoignable.class);
        } finally {
            serveur.stop(0);
        }
        assertThatThrownBy(() -> configuration.coffreDesAncrages(coffre("https://127.0.0.1:1", "", "", "azure-blob"),
                Clock.systemUTC())).isInstanceOf(IllegalStateException.class).hasMessageContaining("Démarrage refusé");
    }

    @Test
    @DisplayName("l'ordonnanceur délègue chaque passage, que le dépôt réussisse, échoue ou n'ait rien à faire")
    void ordonnanceur() {
        AncrerLeJournal ancrer = mock(AncrerLeJournal.class);
        when(ancrer.ancrerPourLOrdonnanceur()).thenReturn(new AncrerLeJournal.Bilan(2, 0),
                new AncrerLeJournal.Bilan(0, 1), new AncrerLeJournal.Bilan(0, 0));
        OrdonnanceurDesAncrages ordonnanceur = new OrdonnanceurDesAncrages(ancrer, PeriodeDesTemoins.parDefaut());

        ordonnanceur.ancrerLeJournal();
        ordonnanceur.ancrerLeJournal();
        ordonnanceur.ancrerLeJournal();

        verify(ancrer, times(3)).ancrerPourLOrdonnanceur();
    }

    @Test
    @DisplayName("la période de dépôt des témoins se règle de 5 à 60 minutes; hors bornes, le démarrage échoue (ADR-0135)")
    void periodeDesTemoins() {
        ConfigurationDesAncrages.Coffre parDefaut = coffre("", "", "");
        assertThat(configuration.periodeDesTemoins(parDefaut).duree()).isEqualTo(Duration.ofMinutes(15));
        assertThat(configuration.periodeDesTemoins(new ConfigurationDesAncrages.Coffre("", "seau", "r", "", "", "",
                Period.ofDays(366), "s3", Duration.ofMinutes(5))).duree()).isEqualTo(Duration.ofMinutes(5));
        assertThatThrownBy(() -> configuration.periodeDesTemoins(new ConfigurationDesAncrages.Coffre("", "seau", "r",
                "", "", "", Period.ofDays(366), "s3", Duration.ofMinutes(2))))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee.class);
        assertThatThrownBy(() -> configuration.periodeDesTemoins(new ConfigurationDesAncrages.Coffre("", "seau", "r",
                "", "", "", Period.ofDays(366), "s3", Duration.ofHours(2))))
                .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee.class);
    }

    @Test
    @DisplayName("l'ordonnanceur suit la période réglée, et son verrou reste plus court que la plus courte période")
    void ordonnanceurSuitLaPeriode() throws NoSuchMethodException {
        java.lang.reflect.Method passage = OrdonnanceurDesAncrages.class.getMethod("ancrerLeJournal");
        assertThat(passage.getAnnotation(org.springframework.scheduling.annotation.Scheduled.class).fixedDelayString())
                .isEqualTo("${telesoin.journal.ancrage.periode:PT15M}");
        String verrou = passage.getAnnotation(net.javacrumbs.shedlock.spring.annotation.SchedulerLock.class)
                .lockAtLeastFor();
        assertThat(Duration.parse(verrou.substring(verrou.indexOf(':') + 1, verrou.length() - 1)))
                .isLessThan(PeriodeDesTemoins.MINIMALE);
    }
}
