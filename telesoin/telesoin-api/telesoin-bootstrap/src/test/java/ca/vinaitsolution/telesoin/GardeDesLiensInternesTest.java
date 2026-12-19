package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.GardeDesLiensInternes.LienInterne;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.CourtierEnMemoire;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RelaisVersUnCourtierExterne;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.Ordered;

/** Devis 16.9 (ADR-0131) : en production, l'antivirus et le courtier temps réel ne se joignent qu'en TLS. */
@DisplayName("Garde des liens internes et choix du courtier temps réel (ADR-0131)")
class GardeDesLiensInternesTest {

    private static final LienInterne ANTIVIRUS_CHIFFRE = new LienInterne("antivirus (clamd)", true, true);
    private static final LienInterne COURTIER_EN_CLAIR = new LienInterne("courtier temps réel", true, false);
    private static final LienInterne COURTIER_INUTILISE = new LienInterne("courtier temps réel", false, false);

    /** Une autorité réelle (premier certificat du magasin de la JVM), écrite en PEM. */
    static Path autorite() throws Exception {
        KeyStore magasin = KeyStore.getInstance(KeyStore.getDefaultType());
        try (var flux = Files.newInputStream(Path.of(System.getProperty("java.home"), "lib", "security", "cacerts"))) {
            magasin.load(flux, null);
        }
        Path fichier = Files.createTempFile("autorite-liens-internes", ".crt");
        fichier.toFile().deleteOnExit();
        Files.writeString(fichier, "-----BEGIN CERTIFICATE-----\n" + Base64.getMimeEncoder(64, "\n".getBytes())
                .encodeToString(magasin.getCertificate(magasin.aliases().nextElement()).getEncoded())
                + "\n-----END CERTIFICATE-----\n");
        return fichier;
    }

    @Test
    @DisplayName("TLS exigé : un lien utilisé en clair fait refuser le démarrage, en le nommant")
    void refuseUnLienEnClair() {
        GardeDesLiensInternes garde = new GardeDesLiensInternes(true, List.of(ANTIVIRUS_CHIFFRE, COURTIER_EN_CLAIR));

        assertThatThrownBy(() -> garde.run(null)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("courtier temps réel").hasMessageNotContaining("antivirus")
                .hasMessageContaining("ADR-0131");
        assertThat(garde.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE);
    }

    @Test
    @DisplayName("TLS exigé : des liens chiffrés, ou des services non utilisés, laissent démarrer")
    void admetLesLiensChiffresEtLesServicesAbsents() {
        assertThatCode(() -> new GardeDesLiensInternes(true, List.of(ANTIVIRUS_CHIFFRE, COURTIER_INUTILISE))
                .run(null)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("TLS non exigé (poste de développement) : le clair est admis")
    void horsProduction() {
        assertThatCode(() -> new GardeDesLiensInternes(false, List.of(COURTIER_EN_CLAIR)).run(null))
                .doesNotThrowAnyException();
        assertThatThrownBy(() -> new LienInterne(null, true, true)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("la garde se compose des réglages de l'antivirus et du courtier")
    void composition() {
        ConfigurationAntivirus.ServiceClamAv antivirus = new ConfigurationAntivirus.ServiceClamAv("clamav", 3311,
                Duration.ofSeconds(2), Duration.ofSeconds(30), 26_214_400, "");
        ConfigurationDuCourtierTempsReel.CourtierTempsReel sansCourtier =
                new ConfigurationDuCourtierTempsReel.CourtierTempsReel("", 61613, "", "", "");

        ConfigurationDesLiensInternes configuration = new ConfigurationDesLiensInternes();
        ConfigurationDesRoutes.Adresses sansRoutes = configuration.adressesDesRoutes("", "", "");
        GardeDesLiensInternes garde = configuration.gardeDesLiensInternes(antivirus, sansCourtier, sansRoutes, true);
        GardeDesLiensInternes sansAntivirus = configuration.gardeDesLiensInternes(
                new ConfigurationAntivirus.ServiceClamAv(null, 3310, Duration.ofSeconds(2), Duration.ofSeconds(30),
                        1, ""), sansCourtier, sansRoutes, true);

        assertThatThrownBy(() -> garde.run(null)).hasMessageContaining("antivirus (clamd)");
        assertThatCode(() -> sansAntivirus.run(null)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("ADR-0277 : un moteur des routes joint en clair fait refuser le démarrage; en https, il est admis")
    void moteursDesRoutes() {
        ConfigurationDesLiensInternes configuration = new ConfigurationDesLiensInternes();
        ConfigurationAntivirus.ServiceClamAv sansAntivirus = new ConfigurationAntivirus.ServiceClamAv(null, 3310,
                Duration.ofSeconds(2), Duration.ofSeconds(30), 1, "");
        ConfigurationDuCourtierTempsReel.CourtierTempsReel sansCourtier =
                new ConfigurationDuCourtierTempsReel.CourtierTempsReel("", 61613, "", "", "");

        GardeDesLiensInternes enClair = configuration.gardeDesLiensInternes(sansAntivirus, sansCourtier,
                configuration.adressesDesRoutes("https://geocodeur:8443", "http://itineraires:5000", ""), true);
        GardeDesLiensInternes chiffres = configuration.gardeDesLiensInternes(sansAntivirus, sansCourtier,
                configuration.adressesDesRoutes("https://geocodeur:8443", "https://itineraires:8443",
                        "https://optimiseur:8443"), true);

        assertThatThrownBy(() -> enClair.run(null)).hasMessageContaining("moteurs des routes (cartographie)");
        assertThatCode(() -> chiffres.run(null)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("sans hôte, le courtier en mémoire; avec un hôte, le relais — chiffré quand l'autorité est donnée")
    void choixDuCourtier() throws Exception {
        ConfigurationDuCourtierTempsReel configuration = new ConfigurationDuCourtierTempsReel();
        ConfigurationDuCourtierTempsReel.CourtierTempsReel chiffre =
                new ConfigurationDuCourtierTempsReel.CourtierTempsReel(" courtier-temps-reel ", 61614, "telesoin",
                        "secret", autorite().toString());
        ConfigurationDuCourtierTempsReel.CourtierTempsReel enClair =
                new ConfigurationDuCourtierTempsReel.CourtierTempsReel("courtier-temps-reel", 61613, "telesoin",
                        "secret", null);

        assertThat(configuration.courtierDesDiffusions(new ConfigurationDuCourtierTempsReel.CourtierTempsReel(
                null, 61613, "", "", ""))).isInstanceOf(CourtierEnMemoire.class);
        assertThat(configuration.courtierDesDiffusions(chiffre)).isInstanceOf(RelaisVersUnCourtierExterne.class);
        assertThat(configuration.courtierDesDiffusions(enClair)).isInstanceOf(RelaisVersUnCourtierExterne.class);
        assertThat(chiffre.estChiffre()).isTrue();
        assertThat(enClair.estChiffre()).isFalse();
        assertThat(chiffre.toString()).contains("chiffre=true").doesNotContain("secret");
    }

    @Test
    @DisplayName("les propriétés telesoin.tempsreel.courtier.* se lient, avec leurs valeurs par défaut")
    void proprietes() {
        new ApplicationContextRunner().withUserConfiguration(Proprietes.class)
                .withPropertyValues("telesoin.tempsreel.courtier.hote=courtier-temps-reel")
                .run(contexte -> {
                    ConfigurationDuCourtierTempsReel.CourtierTempsReel lie = contexte.getBean(
                            ConfigurationDuCourtierTempsReel.CourtierTempsReel.class);
                    assertThat(lie.estExterne()).isTrue();
                    assertThat(lie.port()).isEqualTo(61613);
                    assertThat(lie.estChiffre()).isFalse();
                });
    }

    @EnableConfigurationProperties(ConfigurationDuCourtierTempsReel.CourtierTempsReel.class)
    static class Proprietes {
    }
}
