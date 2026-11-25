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
import java.time.Clock;
import java.time.Period;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Configuration et ordonnanceur des témoins du journal (Devis 16.14, ADR-0115)")
class ConfigurationDesAncragesTest {

    private final ConfigurationDesAncrages configuration = new ConfigurationDesAncrages();

    private static ConfigurationDesAncrages.Coffre coffre(String adresse, String cle, String autorite) {
        return new ConfigurationDesAncrages.Coffre(adresse, "seau", "ca-central-1", cle, "secret", autorite,
                Period.ofMonths(13));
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
