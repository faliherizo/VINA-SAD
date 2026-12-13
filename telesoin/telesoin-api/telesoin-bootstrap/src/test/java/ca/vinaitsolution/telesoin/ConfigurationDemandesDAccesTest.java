package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.application.identite.TropDeTentatives;
import ca.vinaitsolution.telesoin.infrastructure.securite.CompteurDeTentativesEnMemoire;
import ca.vinaitsolution.telesoin.infrastructure.web.DemandesDAccesController;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Configuration de la demande d'accès au portail : clé du défi et frein des envois (US-650)")
class ConfigurationDemandesDAccesTest {

    private static final String CLE = "une clé partagée d'au moins trente-deux caractères";
    private static final Clock HORLOGE = Clock.fixed(Instant.parse("2026-12-12T15:00:00Z"), ZoneOffset.UTC);

    private static ConfigurationDemandesDAcces.Reglages reglages(String cle, int parAdresse) {
        return new ConfigurationDemandesDAcces.Reglages(cle, 0, 10,
                new FreinDesTentatives.Limite(parAdresse, Duration.ofHours(1)),
                new FreinDesTentatives.Limite(100, Duration.ofHours(1)));
    }

    @Test
    @DisplayName("la clé partagée est prise telle quelle : un défi émis par une instance est admis par une autre")
    void clePartagee() {
        assertThat(ConfigurationDemandesDAcces.cle("  " + CLE + " ")).isEqualTo(CLE.getBytes(StandardCharsets.UTF_8));
        DemandesDAccesController.Garde une = ConfigurationDemandesDAcces.garde(reglages(CLE, 5),
                new CompteurDeTentativesEnMemoire(HORLOGE), HORLOGE);
        DemandesDAccesController.Garde autre = ConfigurationDemandesDAcces.garde(reglages(CLE, 5),
                new CompteurDeTentativesEnMemoire(HORLOGE), HORLOGE);

        assertThat(autre.defi().admet(une.defi().emettre().defi(), "0", null)).isTrue();
    }

    @Test
    @DisplayName("sans clé, une clé aléatoire de 32 octets propre à l'instance; trop courte, le démarrage est refusé")
    void cleAbsenteOuCourte() {
        assertThat(ConfigurationDemandesDAcces.cle(null)).hasSize(32);
        assertThat(ConfigurationDemandesDAcces.cle(" ")).hasSize(32).isNotEqualTo(ConfigurationDemandesDAcces.cle(""));
        assertThatThrownBy(() -> ConfigurationDemandesDAcces.cle("trop courte"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("32 caractères");
    }

    @Test
    @DisplayName("le frein de la garde applique la limite par adresse")
    void freinParAdresse() {
        DemandesDAccesController.Garde garde = ConfigurationDemandesDAcces.garde(reglages(CLE, 1),
                new CompteurDeTentativesEnMemoire(HORLOGE), HORLOGE);
        garde.frein().exiger("203.0.113.9", "toutes");

        assertThatThrownBy(() -> garde.frein().exiger("203.0.113.9", "toutes")).isInstanceOf(TropDeTentatives.class);
    }
}
