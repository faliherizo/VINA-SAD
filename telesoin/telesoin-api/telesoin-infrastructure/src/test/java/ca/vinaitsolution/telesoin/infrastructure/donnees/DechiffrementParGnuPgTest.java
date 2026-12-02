package ca.vinaitsolution.telesoin.infrastructure.donnees;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.donnees.ArchiveChiffree;
import ca.vinaitsolution.telesoin.domain.donnees.ChiffrementDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.images.builder.Transferable;
import org.testcontainers.utility.DockerImageName;

/**
 * ADR-0083 — l'archive chiffrée par la plateforme s'ouvre avec l'outil standard du marché, sans outil maison :
 * {@code gpg --decrypt}, la commande remise à l'organisme, exécutée telle quelle par GnuPG 2.4 dans un conteneur.
 *
 * <p>L'image est {@code postgres:17}, une Debian qui embarque GnuPG et que la chaîne d'essais tient déjà au cache :
 * aucune image ni aucun paquet de plus à télécharger.
 */
@EssaiDIntegration
@DisplayName("Archive chiffrée déchiffrée par GnuPG (ADR-0083)")
class DechiffrementParGnuPgTest {

    private static GenericContainer<?> gnupg;

    @BeforeAll
    static void demarrer() {
        gnupg = new GenericContainer<>(DockerImageName.parse("postgres:17")).withCommand("sleep", "600");
        gnupg.start();
    }

    @AfterAll
    static void arreter() {
        gnupg.stop();
    }

    private static byte[] archiveZip() throws Exception {
        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(octets, StandardCharsets.UTF_8)) {
            zip.putNextEntry(new ZipEntry("manifeste.json"));
            zip.write("{\"format\":\"telesoin-paquet-de-donnees/2\"}".getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        }
        return octets.toByteArray();
    }

    private static ExecResult executer(String... commande) throws Exception {
        ExecResult resultat = gnupg.execInContainer(commande);
        assertThat(resultat.getExitCode()).as(String.join(" ", commande) + " : " + resultat.getStderr()).isZero();
        return resultat;
    }

    @ParameterizedTest(name = "clé {0}")
    @ValueSource(strings = {"rsa", "curve25519"})
    @DisplayName("gpg --decrypt rend l'archive à l'octet près, et la somme SHA-256 du fichier chiffré est celle de la preuve")
    void gpgDechiffre(String famille) throws Exception {
        ClesOpenPgpDEssai.Trousseau trousseau = "rsa".equals(famille)
                ? ClesOpenPgpDEssai.rsa3072() : ClesOpenPgpDEssai.curve25519();
        Clock horloge = Clock.fixed(ClesOpenPgpDEssai.MAINTENANT, ZoneOffset.UTC);
        byte[] archive = archiveZip();
        ByteArrayOutputStream chiffre = new ByteArrayOutputStream();
        ArchiveChiffree enCours = new ChiffreurOpenPgp(new SecureRandom(), horloge).ouvrir(
                new LecteurDeClePubliqueOpenPgp(horloge).lire(trousseau.armure()),
                new EnTeteDuPaquet(UUID.randomUUID(), IdentifiantEtablissement.capitaleNationale(),
                        ClesOpenPgpDEssai.MAINTENANT, "admin"), chiffre);
        enCours.flux().write(archive);
        ChiffrementDuPaquet preuve = enCours.terminer();
        String repertoire = "/tmp/" + famille;
        gnupg.copyFileToContainer(Transferable.of(trousseau.armureSecrete()), repertoire + "/cle-privee.asc");
        gnupg.copyFileToContainer(Transferable.of(chiffre.toByteArray()), repertoire + "/donnees.zip.gpg");

        executer("gpg", "--batch", "--homedir", repertoire, "--import", repertoire + "/cle-privee.asc");
        executer("gpg", "--batch", "--homedir", repertoire, "--output", repertoire + "/donnees.zip",
                "--decrypt", repertoire + "/donnees.zip.gpg");
        ExecResult somme = executer("sha256sum", repertoire + "/donnees.zip.gpg");
        byte[] dechiffre = gnupg.copyFileFromContainer(repertoire + "/donnees.zip",
                entree -> entree.readAllBytes());

        assertThat(dechiffre).isEqualTo(archive);
        assertThat(somme.getStdout()).startsWith(preuve.empreinte().valeur());
    }
}
