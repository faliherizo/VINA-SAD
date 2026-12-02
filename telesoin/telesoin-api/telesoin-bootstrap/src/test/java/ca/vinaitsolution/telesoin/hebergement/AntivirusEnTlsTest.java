package ca.vinaitsolution.telesoin.hebergement;

import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.DEMARRAGE;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.antivirus.EtatDAnalyse;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.CertificatsDEssai;
import ca.vinaitsolution.telesoin.infrastructure.antivirus.AnalyseurClamAv;
import ca.vinaitsolution.telesoin.infrastructure.transport.AutoriteDesLiensInternes;
import ca.vinaitsolution.telesoin.infrastructure.transport.CanalEnClair;
import ca.vinaitsolution.telesoin.infrastructure.transport.CanalTls;
import ca.vinaitsolution.telesoin.infrastructure.transport.CanalVersLeService;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

/**
 * L'antivirus joint en TLS (Devis 16.9, ADR-0131, US-511) : {@code clamd} réel, image officielle, n'écoutant que sur
 * sa boucle locale ({@code outils/tls/clamd-sur-boucle-locale.sh}), derrière le relais TLS livré qui partage son
 * espace réseau — la configuration du docker-compose. L'adaptateur {@link AnalyseurClamAv} passe par
 * {@link CanalTls} : certificat vérifié contre l'autorité des liens internes, nom d'hôte compris.
 */
@EssaiDIntegration
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Antivirus (clamd) joint en TLS vérifié, clair refusé (Devis 16.9, ADR-0131)")
class AntivirusEnTlsTest {

    /** Fichier d'essai EICAR, reconnu par tout antivirus; inoffensif. */
    private static final byte[] EICAR = ("X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*")
            .getBytes(StandardCharsets.US_ASCII);
    private static final int CLAIR = 3310;
    private static final int TLS = 3311;
    private static final int TLS_AUTRE_NOM = 3312;

    private Network reseau;
    private GenericContainer<?> outillage;
    private GenericContainer<?> clamav;
    private GenericContainer<?> relais;
    private GenericContainer<?> relaisAutreNom;
    private AutoriteDesLiensInternes autorite;
    private AutoriteDesLiensInternes autreAutorite;
    private AutoriteDesLiensInternes autoriteDuCertificatAutreNom;

    @BeforeAll
    @SuppressWarnings("resource") // arrêtés en fin de classe
    void demarrer() throws Exception {
        reseau = Network.newNetwork();
        outillage = BacASableDHebergement.outillage(reseau);
        outillage.start();
        CertificatsDEssai certificats = BacASableDHebergement.certificats(outillage, "clamav");
        CertificatsDEssai autreNom = BacASableDHebergement.certificats(outillage, true, "autre-service");
        autorite = autorite(certificats.autorite());
        autoriteDuCertificatAutreNom = autorite(autreNom.autorite());
        autreAutorite = autorite(BacASableDHebergement.certificats(outillage, "clamav").autorite());

        clamav = new GenericContainer<>("clamav/clamav:1.4").withNetwork(reseau).withNetworkAliases("clamav")
                .withEnv("CLAMAV_NO_FRESHCLAMD", "true")
                .withCopyFileToContainer(MountableFile.forHostPath(
                        BacASableDHebergement.outil("tls/clamd-sur-boucle-locale.sh"), 0755),
                        "/outils/clamd-sur-boucle-locale.sh")
                .withCreateContainerCmdModifier(commande -> commande.withEntrypoint(
                        "/bin/sh", "/outils/clamd-sur-boucle-locale.sh"))
                .withExposedPorts(CLAIR, TLS, TLS_AUTRE_NOM)
                .waitingFor(Wait.forLogMessage(".*socket found, clamd started.*", 1).withStartupTimeout(DEMARRAGE));
        clamav.start();
        relais = BacASableDHebergement.relaisTlsDeService(clamav, certificats, TLS, CLAIR);
        relais.start();
        relaisAutreNom = BacASableDHebergement.relaisTlsDeService(clamav, autreNom, TLS_AUTRE_NOM, CLAIR);
        relaisAutreNom.start();
    }

    @AfterAll
    void arreter() {
        for (GenericContainer<?> conteneur : new GenericContainer<?>[] {relaisAutreNom, relais, clamav, outillage}) {
            if (conteneur != null) {
                conteneur.stop();
            }
        }
        if (reseau != null) {
            reseau.close();
        }
    }

    private static AutoriteDesLiensInternes autorite(byte[] pem) throws Exception {
        Path fichier = Files.createTempFile("autorite-liens-internes", ".crt");
        Files.write(fichier, pem);
        fichier.toFile().deleteOnExit();
        return AutoriteDesLiensInternes.depuis(fichier);
    }

    private AnalyseurClamAv analyseur(int port, CanalVersLeService canal) {
        return new AnalyseurClamAv(new AnalyseurClamAv.Service(clamav.getHost(), clamav.getMappedPort(port),
                Duration.ofSeconds(10), Duration.ofSeconds(60), 8L * 1024 * 1024), canal);
    }

    @Test
    @DisplayName("le fichier d'essai EICAR, transmis en TLS, est reconnu comme menace; un fichier sain passe")
    void eicarParTls() {
        AnalyseurClamAv parTls = analyseur(TLS, new CanalTls(autorite));

        Analyse eicar = parTls.analyser("eicar.com", EICAR);
        assertThat(eicar.etat()).isEqualTo(EtatDAnalyse.MENACE);
        assertThat(eicar.detail()).containsIgnoringCase("eicar");
        assertThat(parTls.analyser("compte-rendu.pdf", "%PDF-1.7 contenu sain".getBytes(StandardCharsets.US_ASCII))
                .etat()).isEqualTo(EtatDAnalyse.SAIN);
    }

    @Test
    @DisplayName("clamd n'écoute plus en clair sur le réseau : le 3310 est fermé, seul le 3311 (TLS) répond")
    void clairFermeSurLeReseau() throws Exception {
        ExecResult clair = outillage.execInContainer("sh", "-c", "nc -z -w 5 clamav " + CLAIR);
        ExecResult chiffre = outillage.execInContainer("sh", "-c", "nc -z -w 5 clamav " + TLS);

        assertThat(clair.getExitCode()).as("port en clair joignable depuis le réseau de la pile").isNotZero();
        assertThat(chiffre.getExitCode()).isZero();
        assertThat(analyseur(CLAIR, new CanalEnClair()).analyser("eicar.com", EICAR).etat())
                .as("le port en clair publié ne mène à aucun clamd").isEqualTo(EtatDAnalyse.NON_ANALYSE);
    }

    @Test
    @DisplayName("un client en clair sur le port TLS n'obtient aucune analyse")
    void clairSurLePortTls() {
        assertThat(analyseur(TLS, new CanalEnClair()).analyser("eicar.com", EICAR).etat())
                .isEqualTo(EtatDAnalyse.NON_ANALYSE);
    }

    @Test
    @DisplayName("un certificat d'une autre autorité est refusé : non analysé, jamais sain")
    void autoriteInconnue() {
        Analyse analyse = analyseur(TLS, new CanalTls(autreAutorite)).analyser("eicar.com", EICAR);

        assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
        // Le libellé de l'échec vient du JDK et change d'une version à l'autre (« certificate » sous 25,
        // « PKIX path validation failed … trust anchors » sous 21) : on exige un refus de la chaîne de confiance.
        assertThat(analyse.detail()).containsPattern("(?i)certif|pkix|trust anchor");
    }

    @Test
    @DisplayName("un certificat de la bonne autorité, mais pour un autre nom, est refusé")
    void nomDifferent() {
        Analyse analyse = analyseur(TLS_AUTRE_NOM, new CanalTls(autoriteDuCertificatAutreNom))
                .analyser("eicar.com", EICAR);

        assertThat(analyse.etat()).isEqualTo(EtatDAnalyse.NON_ANALYSE);
        assertThat(analyse.detail()).containsIgnoringCase("name");
    }

    @Test
    @DisplayName("TLS 1.1, proposé par le client, est refusé par une alerte du relais")
    void tls11Refuse() throws Exception {
        ExecResult sonde = outillage.execInContainer("sh", "-c", "openssl s_client -connect clamav:" + TLS
                + " -servername clamav -tls1_1 -cipher DEFAULT:@SECLEVEL=0 </dev/null 2>&1");

        assertThat(sonde.getStdout()).contains("alert protocol version").doesNotContain("CONNECTION ESTABLISHED");
    }
}
