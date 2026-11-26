package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.interfacage.SourceDeFichiers;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyPair;
import java.security.PublicKey;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.apache.sshd.common.config.keys.KeyUtils;
import org.apache.sshd.common.config.keys.writer.openssh.OpenSSHKeyPairResourceWriter;
import org.apache.sshd.common.digest.BuiltinDigests;
import org.apache.sshd.common.file.virtualfs.VirtualFileSystemFactory;
import org.apache.sshd.common.keyprovider.KeyPairProvider;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider;
import org.apache.sshd.sftp.server.SftpSubsystemFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Réception SFTP contre un serveur SFTP réel (Apache MINA SSHD embarqué), bac à sable du serveur où I-CLSC dépose ses
 * lots (critère 19.8, ADR-0112) : seuls les fichiers {@code .tsi} sont à recevoir, dans l'ordre de leur nom; un fichier
 * reçu est classé sous {@code recus}; une clé d'hôte inattendue fait refuser la réception.
 */
@DisplayName("Réception SFTP sur serveur embarqué (ADR-0112)")
class SourceDeFichiersSftpTest {

    @TempDir Path racine;
    @TempDir Path cles;
    private SshServer serveur;
    private String empreinte;
    private PublicKey cleAutorisee;

    @BeforeEach
    void demarrer() throws Exception {
        Files.createDirectories(racine.resolve("sortant"));
        serveur = SshServer.setUpDefaultServer();
        serveur.setPort(0);
        SimpleGeneratorHostKeyProvider hote = new SimpleGeneratorHostKeyProvider(cles.resolve("hote.ser"));
        serveur.setKeyPairProvider(hote);
        serveur.setPasswordAuthenticator((utilisateur, motDePasse, session) ->
                "iclsc".equals(utilisateur) && "essai-seulement".equals(motDePasse));
        serveur.setPublickeyAuthenticator((utilisateur, cle, session) ->
                "iclsc".equals(utilisateur) && KeyUtils.compareKeys(cle, cleAutorisee));
        serveur.setSubsystemFactories(List.of(new SftpSubsystemFactory()));
        serveur.setFileSystemFactory(new VirtualFileSystemFactory(racine));
        serveur.start();
        KeyPair cleDHote = hote.loadKeys(null).iterator().next();
        empreinte = KeyUtils.getFingerPrint(BuiltinDigests.sha256, cleDHote.getPublic());
    }

    @AfterEach
    void arreter() throws Exception {
        serveur.stop(true);
    }

    private SourceDeFichiersSftp source(String empreinteAttendue, Optional<Path> cle, Optional<String> motDePasse) {
        return new SourceDeFichiersSftp(new DepotDeFichiersSftp.Acces("127.0.0.1", serveur.getPort(), "iclsc", cle,
                motDePasse, empreinteAttendue, "/sortant", Duration.ofSeconds(10)));
    }

    private SourceDeFichiersSftp parMotDePasse() {
        return source(empreinte, Optional.empty(), Optional.of("essai-seulement"));
    }

    @Test
    @DisplayName("à recevoir : les seuls fichiers .tsi du répertoire, triés par nom; ni autre extension ni répertoire")
    void aRecevoir() throws Exception {
        Path sortant = racine.resolve("sortant");
        Files.writeString(sortant.resolve("L-2.tsi"), "deux");
        Files.writeString(sortant.resolve("L-1.tsi"), "un");
        Files.writeString(sortant.resolve("notes.txt"), "pas un lot");
        Files.createDirectories(sortant.resolve("dossier.tsi"));

        assertThat(parMotDePasse().aRecevoir()).containsExactly("L-1.tsi", "L-2.tsi");
    }

    @Test
    @DisplayName("un lot est lu entier; classé, il passe sous « recus », créé au premier classement puis réutilisé")
    void lireEtClasser() throws Exception {
        Path sortant = racine.resolve("sortant");
        Files.writeString(sortant.resolve("L-1.tsi"), "EN|TSI1|é\n", StandardCharsets.UTF_8);
        Files.writeString(sortant.resolve("L-2.tsi"), "EN|TSI1|2\n", StandardCharsets.UTF_8);
        SourceDeFichiersSftp source = parMotDePasse();

        assertThat(new String(source.lire("L-1.tsi"), StandardCharsets.UTF_8)).isEqualTo("EN|TSI1|é\n");
        source.classer("L-1.tsi");
        assertThat(sortant.resolve("recus/L-1.tsi")).hasContent("EN|TSI1|é\n");
        source.classer("L-2.tsi");
        assertThat(sortant.resolve("recus/L-2.tsi")).hasContent("EN|TSI1|2\n");
        assertThat(source.aRecevoir()).isEmpty();
    }

    @Test
    @DisplayName("un lot reçu deux fois remplace le premier classé : le classement ne bloque pas la reprise")
    void reclassement() throws Exception {
        Path sortant = racine.resolve("sortant");
        Files.createDirectories(sortant.resolve("recus"));
        Files.writeString(sortant.resolve("recus/L-1.tsi"), "ancien");
        Files.writeString(sortant.resolve("L-1.tsi"), "nouveau");

        parMotDePasse().classer("L-1.tsi");

        assertThat(sortant.resolve("recus/L-1.tsi")).hasContent("nouveau");
        assertThat(sortant.resolve("L-1.tsi")).doesNotExist();
    }

    @Test
    @DisplayName("par clé privée OpenSSH")
    void parCle() throws Exception {
        KeyPair client = KeyUtils.generateKeyPair(KeyPairProvider.ECDSA_SHA2_NISTP256, 256);
        cleAutorisee = client.getPublic();
        Path privee = cles.resolve("id_ecdsa");
        try (OutputStream sortie = Files.newOutputStream(privee)) {
            OpenSSHKeyPairResourceWriter.INSTANCE.writePrivateKey(client, "essai", null, sortie);
        }
        Files.writeString(racine.resolve("sortant/L-9.tsi"), "neuf");

        assertThat(source(empreinte, Optional.of(privee), Optional.empty()).aRecevoir()).containsExactly("L-9.tsi");
    }

    @Test
    @DisplayName("une autre clé d'hôte, un mauvais mot de passe ou un lot absent : la réception le dit, rien n'est classé")
    void refus() throws Exception {
        Files.writeString(racine.resolve("sortant/L-1.tsi"), "un");

        assertThatThrownBy(() -> source("SHA256:autre", Optional.empty(), Optional.of("essai-seulement"))
                .aRecevoir()).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Réception SFTP impossible chez 127.0.0.1");
        assertThatThrownBy(() -> source(empreinte, Optional.empty(), Optional.of("mauvais")).classer("L-1.tsi"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Réception SFTP impossible");
        assertThatThrownBy(() -> parMotDePasse().lire("absent.tsi"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Réception SFTP impossible");
        assertThat(racine.resolve("sortant/L-1.tsi")).exists();
        assertThat(racine.resolve("sortant/recus")).doesNotExist();
    }

    @Test
    @DisplayName("sans serveur configuré : rien à recevoir, et lire ou classer un lot est refusé, jamais tu")
    void aucune() {
        SourceDeFichiers aucune = SourceDeFichiersSftp.aucune();

        assertThat(aucune.aRecevoir()).isEmpty();
        assertThatThrownBy(() -> aucune.lire("L-1.tsi")).isInstanceOf(IllegalStateException.class)
                .hasMessage("Aucun serveur de réception n'est configuré.");
        assertThatThrownBy(() -> aucune.classer("L-1.tsi")).isInstanceOf(IllegalStateException.class)
                .hasMessage("Aucun serveur de réception n'est configuré.");
    }
}
