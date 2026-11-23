package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
 * Dépôt SFTP contre un serveur SFTP réel (Apache MINA SSHD embarqué), bac à sable du serveur de dépôt I-CLSC
 * (critère 19.3, ADR-0064) : empreinte d'hôte vérifiée, authentification par mot de passe ou par clé, dépôt atomique.
 */
@DisplayName("Dépôt SFTP sur serveur embarqué (ADR-0064)")
class DepotDeFichiersSftpTest {

    @TempDir Path racine;
    @TempDir Path cles;
    private SshServer serveur;
    private String empreinte;
    private PublicKey cleAutorisee;

    @BeforeEach
    void demarrer() throws Exception {
        Files.createDirectories(racine.resolve("depot"));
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

    private DepotDeFichiersSftp depot(String empreinteAttendue, Optional<Path> cle, Optional<String> motDePasse) {
        return new DepotDeFichiersSftp(new DepotDeFichiersSftp.Acces("127.0.0.1", serveur.getPort(), "iclsc", cle,
                motDePasse, empreinteAttendue, "/depot", Duration.ofSeconds(10)));
    }

    @Test
    @DisplayName("par mot de passe : le lot est déposé entier, sans fichier provisoire, et un redépôt le remplace")
    void parMotDePasse() throws Exception {
        DepotDeFichiersSftp depot = depot(empreinte, Optional.empty(), Optional.of("essai-seulement"));
        depot.deposer("LOT-1.tsi", "EN|TSI1\n".getBytes(StandardCharsets.UTF_8));
        depot.deposer("LOT-1.tsi", "EN|TSI1|bis\n".getBytes(StandardCharsets.UTF_8));
        assertThat(Files.readString(racine.resolve("depot/LOT-1.tsi"))).isEqualTo("EN|TSI1|bis\n");
        try (var fichiers = Files.list(racine.resolve("depot"))) {
            assertThat(fichiers.map(chemin -> chemin.getFileName().toString())).containsExactly("LOT-1.tsi");
        }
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
        depot(empreinte, Optional.of(privee), Optional.empty()).deposer("LOT-2.tsi", new byte[] {1, 2});
        assertThat(Files.readAllBytes(racine.resolve("depot/LOT-2.tsi"))).containsExactly(1, 2);
    }

    @Test
    @DisplayName("une autre clé d'hôte, un mauvais mot de passe ou un serveur absent : rien ne part, et le dépôt le dit")
    void refus() {
        assertThatThrownBy(() -> depot("SHA256:autre", Optional.empty(), Optional.of("essai-seulement"))
                .deposer("LOT-3.tsi", new byte[] {1})).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Dépôt SFTP impossible");
        assertThatThrownBy(() -> depot(empreinte, Optional.empty(), Optional.of("mauvais"))
                .deposer("LOT-3.tsi", new byte[] {1})).isInstanceOf(IllegalStateException.class);
        assertThat(racine.resolve("depot/LOT-3.tsi")).doesNotExist();
        assertThatThrownBy(() -> new DepotDeFichiersIndisponible().deposer("LOT-4.tsi", new byte[0]))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Aucun serveur");
    }
}
