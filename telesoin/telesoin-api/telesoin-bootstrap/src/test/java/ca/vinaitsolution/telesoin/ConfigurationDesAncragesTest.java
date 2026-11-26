package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.journal.AncrerLeJournal;
import ca.vinaitsolution.telesoin.infrastructure.journal.CoffreDesAncragesAbsent;
import ca.vinaitsolution.telesoin.infrastructure.journal.CoffreDesAncragesS3;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import com.azure.core.credential.AccessToken;
import com.azure.core.credential.TokenCredential;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.Period;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

@DisplayName("Configuration et ordonnanceur des témoins du journal (Devis 16.14, ADR-0115)")
class ConfigurationDesAncragesTest {

    private final ConfigurationDesAncrages configuration = new ConfigurationDesAncrages();

    private static ConfigurationDesAncrages.Coffre coffre(String adresse, String cle, String autorite) {
        return coffre(adresse, cle, autorite, "s3");
    }

    private static ConfigurationDesAncrages.Coffre coffre(String adresse, String cle, String autorite, String type) {
        return new ConfigurationDesAncrages.Coffre(adresse, "seau", "ca-central-1", cle, "secret", autorite,
                Period.ofMonths(13), type);
    }

    /** Une identité qui rend toujours le même jeton : l'essai ne dépend d'aucun compte Azure. */
    private static final TokenCredential IDENTITE_D_ESSAI = contexte -> Mono.just(new AccessToken("jeton-d-essai",
            OffsetDateTime.now().plusHours(1)));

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
    @DisplayName("un coffre Azure Blob injoignable au démarrage : l'application refuse de démarrer, en le nommant")
    void azureInjoignableAuDemarrage() {
        assertThatThrownBy(() -> ConfigurationDesAncrages.coffreAzure(coffre("https://127.0.0.1:1", "", "",
                "azure-blob"), IDENTITE_D_ESSAI)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Démarrage refusé").hasMessageContaining("ADR-0134")
                .hasCauseInstanceOf(CoffreDesAncragesInjoignable.class);
    }

    @Test
    @DisplayName("l'ordonnanceur délègue chaque passage, que le dépôt réussisse, échoue ou n'ait rien à faire")
    void ordonnanceur() {
        AncrerLeJournal ancrer = mock(AncrerLeJournal.class);
        when(ancrer.ancrerPourLOrdonnanceur()).thenReturn(new AncrerLeJournal.Bilan(2, 0),
                new AncrerLeJournal.Bilan(0, 1), new AncrerLeJournal.Bilan(0, 0));
        OrdonnanceurDesAncrages ordonnanceur = new OrdonnanceurDesAncrages(ancrer);

        ordonnanceur.ancrerLeJournal();
        ordonnanceur.ancrerLeJournal();
        ordonnanceur.ancrerLeJournal();

        verify(ancrer, times(3)).ancrerPourLOrdonnanceur();
    }
}
