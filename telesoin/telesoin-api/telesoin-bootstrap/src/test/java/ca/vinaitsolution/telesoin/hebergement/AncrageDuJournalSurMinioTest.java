package ca.vinaitsolution.telesoin.hebergement;

import static ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.DEMARRAGE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.ConfigurationDesAncrages;
import ca.vinaitsolution.telesoin.application.journal.ContratDuCoffreDesAncrages;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.hebergement.BacASableDHebergement.CertificatsDEssai;
import ca.vinaitsolution.telesoin.domain.journal.AncrageDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncrages;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncragesInjoignable;
import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.NatureDAncrage;
import ca.vinaitsolution.telesoin.domain.journal.TeteDeChaine;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.journal.CoffreDesAncragesS3;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Period;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.Network;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Témoins externes du journal sur un coffre S3 réel à verrou COMPLIANCE (Devis 16.14, ADR-0115, US-471), MinIO comme
 * pour les sauvegardes (ADR-0107) : le seau et le compte sont préparés par le script livré, l'adaptateur est celui que
 * la configuration de l'application construit, joint en TLS sous l'autorité d'essai. Le contrat du port
 * ({@link ContratDuCoffreDesAncrages}, ADR-0134) y est rejoué, comme contre le coffre Azure Blob sur Azurite.
 */
@EssaiDIntegration
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Témoins du journal sur un coffre S3 à verrou COMPLIANCE (Devis 16.14, ADR-0115)")
class AncrageDuJournalSurMinioTest extends ContratDuCoffreDesAncrages {

    private static final String SEAU = "telesoin-temoins-du-journal";
    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("T-ANCRE");
    private static final AncrageDuJournal TEMOIN = new AncrageDuJournal(ICI, NatureDAncrage.TETE,
            new TeteDeChaine(42, new Empreinte("ab".repeat(32))));

    private static final AtomicInteger COMPTEUR = new AtomicInteger();
    private Network reseau;
    private CoffreDesAncrages adaptateurDuContrat;
    private GenericContainer<?> outillage;
    private GenericContainer<?> coffre;
    private Path autorite;

    @BeforeAll
    @SuppressWarnings("resource") // arrêtés en fin de classe
    void demarrer() throws Exception {
        reseau = Network.newNetwork();
        outillage = BacASableDHebergement.outillage(reseau);
        outillage.start();
        CertificatsDEssai certificats = BacASableDHebergement.certificats(outillage, "coffre");
        autorite = Files.createTempFile("autorite-d-essai", ".crt");
        Files.write(autorite, certificats.autorite());
        coffre = new GenericContainer<>(BacASableDHebergement.IMAGE_COFFRE)
                .withNetwork(reseau).withNetworkAliases("coffre")
                .withEnv("MINIO_ROOT_USER", "racine").withEnv("MINIO_ROOT_PASSWORD", "racine-secret-essai")
                .withCopyToContainer(Transferable.of(certificats.certificat(), 0644), "/certificats/public.crt")
                .withCopyToContainer(Transferable.of(certificats.cle(), 0644), "/certificats/private.key")
                .withCommand("server", "/data", "--address", ":9000", "--certs-dir", "/certificats")
                .withExposedPorts(9000)
                .waitingFor(Wait.forLogMessage(".*API: https://.*", 1).withStartupTimeout(DEMARRAGE));
        coffre.start();
        ExecResult preparation = outil("preparer-le-coffre-des-temoins.sh");
        assertThat(preparation.getExitCode()).as(preparation.getStderr()).isZero();
        assertThat(preparation.getStdout()).contains("COMPLIANCE");
        adaptateurDuContrat = adaptateur(SEAU);
    }

    @Override
    protected CoffreDesAncrages coffre() {
        return adaptateurDuContrat;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("S3-" + COMPTEUR.incrementAndGet());
    }

    @AfterAll
    void arreter() throws Exception {
        for (GenericContainer<?> conteneur : new GenericContainer<?>[] {coffre, outillage}) {
            if (conteneur != null) {
                conteneur.stop();
            }
        }
        if (reseau != null) {
            reseau.close();
        }
        if (autorite != null) {
            Files.deleteIfExists(autorite);
        }
    }

    private ExecResult outil(String... commande) throws Exception {
        String[] complete = new String[commande.length + 8];
        System.arraycopy(new String[] {"env", "SSL_CERT_FILE=/tmp/certificats/ca.crt",
            "TELESOIN_COFFRE_ADRESSE=https://coffre:9000", "TELESOIN_COFFRE_RACINE_CLE=racine",
            "TELESOIN_COFFRE_RACINE_SECRET=racine-secret-essai", "TELESOIN_ANCRAGE_SEAU=" + SEAU,
            "TELESOIN_ANCRAGE_CLE=temoins", "TELESOIN_ANCRAGE_SECRET=temoins-secret-essai"}, 0, complete, 0, 8);
        System.arraycopy(commande, 0, complete, 8, commande.length);
        return outillage.execInContainer(complete);
    }

    /** Le client objet sous le compte des témoins, celui de l'API. */
    private ExecResult sousLeCompteDesTemoins(String commande) throws Exception {
        return outillage.execInContainer("sh", "-c", "SSL_CERT_FILE=/tmp/certificats/ca.crt "
                + "MC_HOST_t=https://temoins:temoins-secret-essai@coffre:9000 " + commande);
    }

    /** L'adaptateur S3 tel que la configuration le monte : le contrat se joue contre lui, nommément. */
    private CoffreDesAncragesS3 adaptateur(String seau) throws Exception {
        return (CoffreDesAncragesS3) new ConfigurationDesAncrages().coffreDesAncrages(new ConfigurationDesAncrages.Coffre(
                "https://localhost:" + coffre.getMappedPort(9000), seau, "ca-central-1", "temoins",
                "temoins-secret-essai", autorite.toString(), Period.ofDays(366), "s3",
                java.time.Duration.ofMinutes(15)), Clock.systemUTC());
    }

    @Test
    @DisplayName("un témoin déposé se relit; redéposé, il ne se double pas; un autre établissement ne le voit pas")
    void deposerEtRelire() throws Exception {
        CoffreDesAncrages coffreS3 = adaptateur(SEAU);

        coffreS3.deposer(TEMOIN);
        coffreS3.deposer(TEMOIN);

        assertThat(coffreS3.estConfigure()).isTrue();
        assertThat(coffreS3.deposes(ICI)).containsOnlyOnce(TEMOIN);
        assertThat(coffreS3.deposes(new IdentifiantEtablissement("AUTRE"))).isEmpty();
        ExecResult verrou = outil("sh", "-c", "MC_HOST_r=https://racine:racine-secret-essai@coffre:9000 "
                + "mc retention info --json r/" + SEAU
                + "/journal/T-ANCRE/TETE/42-" + "ab".repeat(32));
        assertThat(verrou.getStdout()).contains("COMPLIANCE");
    }

    @Test
    @DisplayName("le compte de l'API ne peut ni supprimer, ni masquer, ni lever le verrou d'un témoin")
    void temoinIndestructible() throws Exception {
        CoffreDesAncrages coffreS3 = adaptateur(SEAU);
        AncrageDuJournal temoin = new AncrageDuJournal(ICI, NatureDAncrage.EPURATION,
                new TeteDeChaine(7, new Empreinte("cd".repeat(32))));
        coffreS3.deposer(temoin);
        String objet = "t/" + SEAU + "/journal/T-ANCRE/EPURATION/7-" + "cd".repeat(32);

        for (String geste : new String[] {"mc rm " + objet, "mc rm --versions --force " + objet,
            "mc retention clear " + objet, "mc retention set GOVERNANCE 1d " + objet, "mc rb --force t/" + SEAU}) {
            assertThat(sousLeCompteDesTemoins(geste).getExitCode()).as(geste).isNotZero();
        }
        ExecResult racine = outil("sh", "-c", "MC_HOST_r=https://racine:racine-secret-essai@coffre:9000 "
                + "mc rm --versions --force r/" + SEAU + "/journal/T-ANCRE/EPURATION/7-" + "cd".repeat(32));
        assertThat(racine.getStdout() + racine.getStderr()).as("même le compte racine").contains("WORM protected");
        assertThat(coffreS3.deposes(ICI)).contains(temoin);
    }

    @Test
    @DisplayName("un seau sans verrou COMPLIANCE assez long ne reçoit aucun témoin")
    void seauSansVerrou() throws Exception {
        assertThat(outil("sh", "-c", "MC_HOST_r=https://racine:racine-secret-essai@coffre:9000 "
                + "mc mb --ignore-existing r/sans-verrou").getExitCode()).isZero();

        assertThatThrownBy(() -> adaptateur("sans-verrou").deposer(TEMOIN))
                .isInstanceOf(CoffreDesAncragesInjoignable.class);
        assertThatThrownBy(() -> adaptateur("seau-inexistant").deposes(ICI))
                .isInstanceOf(CoffreDesAncragesInjoignable.class).hasMessageContaining("statut");
    }
}
