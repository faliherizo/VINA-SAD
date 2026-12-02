package ca.vinaitsolution.telesoin.infrastructure.antivirus;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.antivirus.ContratDeLAnalyseurDeFichiers;
import ca.vinaitsolution.telesoin.application.doubles.FichierDEssaiEicar;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.AnalyseurDeFichiers;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

/**
 * L'adaptateur ClamAV contre un {@code clamd} réel : l'image officielle {@code clamav/clamav} en conteneur, avec sa
 * base de signatures embarquée (mise à jour en ligne coupée : l'essai est reproductible). Même contrat que
 * l'analyseur non branché et le double simulé (ADR-0094). Le produit retenu par l'organisme, et la mise à jour de ses
 * signatures, restent à fixer (D-11).
 */
@EssaiDIntegration
@DisplayName("Analyseur ClamAV, sur clamd réel en conteneur — contrat du port (ADR-0094)")
class AnalyseurClamAvSurClamdTest extends ContratDeLAnalyseurDeFichiers {

    private static final int PORT = 3310;
    private static GenericContainer<?> clamav;
    private static AnalyseurClamAv analyseur;
    private static AnalyseurClamAv injoignable;

    @BeforeAll
    static void demarrer() throws IOException {
        clamav = new GenericContainer<>(DockerImageName.parse("clamav/clamav:1.4"))
                .withEnv("CLAMAV_NO_FRESHCLAMD", "true")
                .withExposedPorts(PORT)
                .waitingFor(Wait.forLogMessage(".*socket found, clamd started.*", 1)
                        .withStartupTimeout(Duration.ofMinutes(5)));
        clamav.start();
        analyseur = new AnalyseurClamAv(new AnalyseurClamAv.Service(clamav.getHost(), clamav.getMappedPort(PORT),
                Duration.ofSeconds(5), Duration.ofSeconds(30), 8L * 1024 * 1024));
        int ferme;
        try (ServerSocket libere = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
            ferme = libere.getLocalPort();
        }
        injoignable = new AnalyseurClamAv(new AnalyseurClamAv.Service("127.0.0.1", ferme, Duration.ofSeconds(1),
                Duration.ofSeconds(1), 8L * 1024 * 1024));
    }

    @AfterAll
    static void arreter() {
        clamav.stop();
    }

    @Override
    protected AnalyseurDeFichiers analyseur() {
        return analyseur;
    }

    @Override
    protected AnalyseurDeFichiers analyseurIndisponible() {
        return injoignable;
    }

    @Override
    protected boolean rendUnVerdict() {
        return true;
    }

    @Test
    @DisplayName("clamd nomme la signature du fichier d'essai EICAR")
    void signature() {
        Analyse analyse = analyseur.analyser("eicar.com", FichierDEssaiEicar.contenu());

        assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.MENACE);
        assertThat(analyse.detail()).containsIgnoringCase("eicar");
    }

    @Test
    @DisplayName("un fichier de 8 Mo, en plusieurs morceaux, s'analyse; au-delà de la limite, il n'est pas envoyé")
    void taille() {
        byte[] huitMo = new byte[8 * 1024 * 1024];
        assertThat(analyseur.analyser("gros.pdf", huitMo).etat()).isEqualTo(EtatDAnalyse.SAIN);
        assertThat(analyseur.analyser("trop-gros.pdf", new byte[huitMo.length + 1]).etat())
                .isEqualTo(EtatDAnalyse.NON_ANALYSE);
    }

    @Test
    @DisplayName("un délai de réponse trop court pour l'analyse : non analysé, jamais sain")
    void delai() {
        AnalyseurClamAv presse = new AnalyseurClamAv(new AnalyseurClamAv.Service(clamav.getHost(),
                clamav.getMappedPort(PORT), Duration.ofSeconds(5), Duration.ofMillis(1), 64L * 1024 * 1024));

        Analyse analyse = presse.analyser("gros.pdf", new byte[32 * 1024 * 1024]);

        assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
    }
}
