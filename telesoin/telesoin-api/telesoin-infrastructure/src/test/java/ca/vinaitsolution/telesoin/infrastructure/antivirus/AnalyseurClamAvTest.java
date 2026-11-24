package ca.vinaitsolution.telesoin.infrastructure.antivirus;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.infrastructure.antivirus.ClamdSimule.Conduite;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * L'adaptateur ClamAV contre un {@code clamd} simulé (ADR-0094) : le protocole {@code INSTREAM} tel qu'il part sur
 * le fil, la lecture de chaque réponse, et les cas d'erreur — service injoignable, délai dépassé, réponse tronquée ou
 * démesurée, fichier au-delà de la limite — qui donnent tous « non analysé », jamais une exception.
 */
@DisplayName("Analyseur ClamAV — protocole et erreurs, contre un clamd simulé (ADR-0094)")
class AnalyseurClamAvTest {

    private static final byte[] PDF = "%PDF-1.7\nCompte rendu".getBytes(StandardCharsets.UTF_8);

    private static AnalyseurClamAv analyseur(int port, long tailleMaximale) {
        return new AnalyseurClamAv(new AnalyseurClamAv.Service("127.0.0.1", port, Duration.ofSeconds(2),
                Duration.ofMillis(500), tailleMaximale));
    }

    @Nested
    @DisplayName("Protocole et verdicts")
    class Protocole {

        @Test
        @DisplayName("la commande zINSTREAM part, suivie du contenu en morceaux de 64 Kio; « OK » est sain")
        void sain() throws Exception {
            byte[] gros = new byte[AnalyseurClamAv.MORCEAU * 2 + 7];
            Arrays.fill(gros, (byte) 'a');
            try (ClamdSimule clamd = new ClamdSimule(Conduite.REPONDRE, "stream: OK")) {
                Analyse analyse = analyseur(clamd.port(), 1_000_000).analyser("gros.pdf", gros);

                assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.SAIN);
                assertThat(analyse.detail()).contains("aucune menace");
                ClamdSimule.Recu recu = clamd.recu();
                assertThat(recu.commande()).isEqualTo("zINSTREAM");
                assertThat(recu.morceaux()).isEqualTo(3);
                assertThat(recu.contenu()).isEqualTo(gros);
            }
        }

        @Test
        @DisplayName("« FOUND » est une menace, nommée par sa signature")
        void menace() throws Exception {
            try (ClamdSimule clamd = new ClamdSimule(Conduite.REPONDRE, "stream: Win.Test.EICAR_HDB-1 FOUND")) {
                Analyse analyse = analyseur(clamd.port(), 1_000_000).analyser("a.pdf", PDF);

                assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.MENACE);
                assertThat(analyse.detail()).isEqualTo("Win.Test.EICAR_HDB-1");
            }
        }

        @Test
        @DisplayName("un contenu absent part comme un flux vide")
        void vide() throws Exception {
            try (ClamdSimule clamd = new ClamdSimule(Conduite.REPONDRE, "stream: OK")) {
                assertThat(analyseur(clamd.port(), 10).analyser(null, null).etat()).isEqualTo(EtatDAnalyse.SAIN);
                assertThat(clamd.recu().morceaux()).isZero();
            }
        }

        @Test
        @DisplayName("la limite du service (StreamMaxLength) et ses autres erreurs donnent « non analysé », avec la raison")
        void erreursDuService() throws Exception {
            try (ClamdSimule clamd = new ClamdSimule(Conduite.REPONDRE, "INSTREAM size limit exceeded. ERROR")) {
                Analyse analyse = analyseur(clamd.port(), 1_000_000).analyser("a.pdf", PDF);
                assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
                assertThat(analyse.detail()).contains("StreamMaxLength");
            }
            try (ClamdSimule clamd = new ClamdSimule(Conduite.REPONDRE, "stream: Can't allocate memory ERROR")) {
                Analyse analyse = analyseur(clamd.port(), 1_000_000).analyser("a.pdf", PDF);
                assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
                assertThat(analyse.detail()).contains("Can't allocate memory ERROR");
            }
        }

        @Test
        @DisplayName("chaque réponse se lit : avec ou sans préfixe « stream: », une signature vide n'est pas une menace")
        void interpreter() {
            assertThat(AnalyseurClamAv.interpreter("OK").etat()).isEqualTo(EtatDAnalyse.SAIN);
            assertThat(AnalyseurClamAv.interpreter("stream:  OK").etat()).isEqualTo(EtatDAnalyse.SAIN);
            assertThat(AnalyseurClamAv.interpreter("stream: Eicar-Test-Signature FOUND").detail())
                    .isEqualTo("Eicar-Test-Signature");
            assertThat(AnalyseurClamAv.interpreter("stream: FOUND").etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
        }
    }

    @Nested
    @DisplayName("Indisponibilité, délai, taille")
    class Erreurs {

        @Test
        @DisplayName("un fichier au-delà de la limite de l'adaptateur n'est pas envoyé : non analysé")
        void tailleLimite() throws Exception {
            try (ClamdSimule clamd = new ClamdSimule(Conduite.REPONDRE, "stream: OK")) {
                Analyse analyse = analyseur(clamd.port(), PDF.length - 1L).analyser("a.pdf", PDF);

                assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
                assertThat(analyse.detail()).contains("au-delà de la limite").contains(String.valueOf(PDF.length));
            }
            try (ClamdSimule clamd = new ClamdSimule(Conduite.REPONDRE, "stream: OK")) {
                assertThat(analyseur(clamd.port(), PDF.length).analyser("a.pdf", PDF).etat())
                        .as("la limite elle-même s'analyse").isEqualTo(EtatDAnalyse.SAIN);
            }
        }

        @Test
        @DisplayName("un service injoignable : non analysé, la raison dite")
        void injoignable() throws IOException {
            int ferme;
            try (ServerSocket libere = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
                ferme = libere.getLocalPort();
            }
            Analyse analyse = analyseur(ferme, 1_000_000).analyser("a.pdf", PDF);

            assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
            assertThat(analyse.detail()).startsWith("Service antivirus indisponible");
        }

        @Test
        @DisplayName("un service qui se tait au-delà du délai : non analysé, délai dépassé")
        void delai() throws Exception {
            try (ClamdSimule clamd = new ClamdSimule(Conduite.SE_TAIRE, null)) {
                Analyse analyse = analyseur(clamd.port(), 1_000_000).analyser("a.pdf", PDF);

                assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
                assertThat(analyse.detail()).startsWith("Délai dépassé");
            }
        }

        @Test
        @DisplayName("un service qui raccroche ou qui répond sans fin : non analysé, jamais sain")
        void reponsesInvalides() throws Exception {
            try (ClamdSimule clamd = new ClamdSimule(Conduite.RACCROCHER, null)) {
                assertThat(analyseur(clamd.port(), 1_000_000).analyser("a.pdf", PDF).etat())
                        .isEqualTo(EtatDAnalyse.NON_ANALYSE);
            }
            try (ClamdSimule clamd = new ClamdSimule(Conduite.BAVARDER, null)) {
                Analyse analyse = analyseur(clamd.port(), 1_000_000).analyser("a.pdf", PDF);
                assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
                assertThat(analyse.detail()).contains("incomplète");
            }
        }

        @Test
        @DisplayName("une réponse lue jusqu'à la fin du flux sans zéro terminal est incomplète")
        void reponseTronquee() {
            assertThatThrownBy(() -> AnalyseurClamAv.lireLaReponse(new ByteArrayInputStream(
                    "stream: OK".getBytes(StandardCharsets.US_ASCII)))).isInstanceOf(IOException.class)
                    .hasMessageContaining("incomplète");
        }
    }

    @Test
    @DisplayName("la désignation du service est validée : hôte, port, délais et taille")
    void service() {
        Duration seconde = Duration.ofSeconds(1);
        assertThatThrownBy(() -> new AnalyseurClamAv.Service(" ", 3310, seconde, seconde, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnalyseurClamAv.Service(null, 3310, seconde, seconde, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnalyseurClamAv.Service("clamav", 0, seconde, seconde, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnalyseurClamAv.Service("clamav", 65_536, seconde, seconde, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnalyseurClamAv.Service("clamav", 3310, null, seconde, 1))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AnalyseurClamAv.Service("clamav", 3310, seconde, null, 1))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new AnalyseurClamAv.Service("clamav", 3310, seconde, seconde, 0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new AnalyseurClamAv(null)).isInstanceOf(NullPointerException.class);
        assertThat(new AnalyseurClamAv.Service("clamav", 65_535, seconde, seconde, 1).port()).isEqualTo(65_535);
    }
}
