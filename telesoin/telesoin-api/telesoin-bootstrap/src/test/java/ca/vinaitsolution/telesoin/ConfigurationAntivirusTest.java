package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.antivirus.FichierRefuseParLAntivirus;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.domain.antivirus.RegleDesFichiersNonAnalyses;
import ca.vinaitsolution.telesoin.infrastructure.antivirus.AnalyseurClamAv;
import ca.vinaitsolution.telesoin.infrastructure.antivirus.AnalyseurDeFichiersNonBranche;
import ca.vinaitsolution.telesoin.infrastructure.transport.CanalEnClair;
import ca.vinaitsolution.telesoin.infrastructure.transport.CanalTls;
import java.time.Duration;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

/** ADR-0094 : l'analyseur et la règle des fichiers non analysés sont des données de configuration. */
@DisplayName("Choix de l'analyseur antivirus et de la règle (ADR-0094)")
class ConfigurationAntivirusTest {

    private final ConfigurationAntivirus configuration = new ConfigurationAntivirus();

    private static ConfigurationAntivirus.ServiceClamAv service(String hote) {
        return new ConfigurationAntivirus.ServiceClamAv(hote, 3310, Duration.ofSeconds(2), Duration.ofSeconds(30),
                26_214_400, "");
    }

    @Test
    @DisplayName("sans hôte, l'analyseur non branché; avec un hôte, ClamAV")
    void analyseur() {
        assertThat(configuration.analyseurDeFichiers(service(""))).isInstanceOf(AnalyseurDeFichiersNonBranche.class);
        assertThat(configuration.analyseurDeFichiers(service(null))).isInstanceOf(AnalyseurDeFichiersNonBranche.class);
        assertThat(configuration.analyseurDeFichiers(service(" clamav "))).isInstanceOf(AnalyseurClamAv.class);
    }

    @Test
    @DisplayName("avec une autorité, clamd est joint en TLS vérifié; sans, en clair (ADR-0131)")
    void canal() throws Exception {
        ConfigurationAntivirus.ServiceClamAv chiffre = new ConfigurationAntivirus.ServiceClamAv("clamav", 3311,
                Duration.ofSeconds(2), Duration.ofSeconds(30), 26_214_400,
                GardeDesLiensInternesTest.autorite().toString());

        assertThat(chiffre.estChiffre()).isTrue();
        assertThat(chiffre.canal()).isInstanceOf(CanalTls.class);
        assertThat(service("clamav").estChiffre()).isFalse();
        assertThat(service("clamav").canal()).isInstanceOf(CanalEnClair.class);
        assertThat(new ConfigurationAntivirus.ServiceClamAv("clamav", 3311, Duration.ofSeconds(2),
                Duration.ofSeconds(30), 1, null).estChiffre()).isFalse();
        assertThat(configuration.analyseurDeFichiers(chiffre)).isInstanceOf(AnalyseurClamAv.class);
    }

    @Test
    @DisplayName("la règle configurée décide d'un fichier non analysé")
    void regle() {
        byte[] pdf = "%PDF-1.7".getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        assertThat(configuration.controleAntivirus(new AnalyseurDeFichiersNonBranche(),
                RegleDesFichiersNonAnalyses.ACCEPTER_EN_LE_SIGNALANT).exigerAdmissible("a.pdf", pdf).etat())
                .isEqualTo(EtatDAnalyse.NON_ANALYSE);
        assertThatThrownBy(() -> configuration.controleAntivirus(new AnalyseurDeFichiersNonBranche(),
                RegleDesFichiersNonAnalyses.REFUSER).exigerAdmissible("a.pdf", pdf))
                .isInstanceOf(FichierRefuseParLAntivirus.class);
    }

    @Test
    @DisplayName("les propriétés telesoin.antivirus.* se lient, avec leurs valeurs par défaut")
    void proprietes() {
        new ApplicationContextRunner().withUserConfiguration(Proprietes.class)
                .withPropertyValues("telesoin.antivirus.clamav.hote=clamav",
                        "telesoin.antivirus.clamav.delai-de-reponse=PT10S")
                .run(contexte -> {
                    ConfigurationAntivirus.ServiceClamAv lie = contexte.getBean(
                            ConfigurationAntivirus.ServiceClamAv.class);
                    assertThat(lie.hote()).isEqualTo("clamav");
                    assertThat(lie.port()).isEqualTo(3310);
                    assertThat(lie.delaiDeConnexion()).isEqualTo(Duration.ofSeconds(2));
                    assertThat(lie.delaiDeReponse()).isEqualTo(Duration.ofSeconds(10));
                    assertThat(lie.tailleMaximale()).isEqualTo(26_214_400L);
                });
    }

    @EnableConfigurationProperties(ConfigurationAntivirus.ServiceClamAv.class)
    static class Proprietes {
    }
}
