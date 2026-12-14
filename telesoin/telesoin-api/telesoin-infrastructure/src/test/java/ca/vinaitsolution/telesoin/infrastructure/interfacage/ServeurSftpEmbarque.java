package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.apache.sshd.common.config.keys.KeyUtils;
import org.apache.sshd.common.digest.BuiltinDigests;
import org.apache.sshd.common.file.virtualfs.VirtualFileSystemFactory;
import org.apache.sshd.server.SshServer;
import org.apache.sshd.server.keyprovider.SimpleGeneratorHostKeyProvider;
import org.apache.sshd.sftp.server.SftpSubsystemFactory;

/**
 * Un serveur SFTP réel, embarqué (Apache MINA SSHD), pour les suites de contrat du dépôt et de la source de fichiers
 * (US-651) : compte {@code iclsc} par mot de passe, clé d'hôte générée et son empreinte, racine dans un dossier
 * temporaire. C'est la doublure du serveur de dépôt de l'organisme (E-01).
 */
final class ServeurSftpEmbarque implements AutoCloseable {

    static final String UTILISATEUR = "iclsc";
    static final String MOT_DE_PASSE = "essai-seulement";

    private final SshServer serveur = SshServer.setUpDefaultServer();
    private final Path racine;
    private final String empreinte;

    ServeurSftpEmbarque(Path racine, Path cles) {
        this.racine = racine;
        try {
            SimpleGeneratorHostKeyProvider hote = new SimpleGeneratorHostKeyProvider(cles.resolve("hote.ser"));
            serveur.setPort(0);
            serveur.setKeyPairProvider(hote);
            serveur.setPasswordAuthenticator((utilisateur, motDePasse, session) ->
                    UTILISATEUR.equals(utilisateur) && MOT_DE_PASSE.equals(motDePasse));
            serveur.setSubsystemFactories(List.of(new SftpSubsystemFactory()));
            serveur.setFileSystemFactory(new VirtualFileSystemFactory(racine));
            serveur.start();
            empreinte = KeyUtils.getFingerPrint(BuiltinDigests.sha256,
                    hote.loadKeys(null).iterator().next().getPublic());
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
    }

    /** L'accès d'un client à ce serveur, sous ce répertoire (créé au besoin). */
    DepotDeFichiersSftp.Acces acces(String repertoire) {
        try {
            Files.createDirectories(racine.resolve(repertoire));
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
        return new DepotDeFichiersSftp.Acces("127.0.0.1", serveur.getPort(), UTILISATEUR, Optional.empty(),
                Optional.of(MOT_DE_PASSE), empreinte, "/" + repertoire, Duration.ofSeconds(10));
    }

    /** Un accès vers un port où rien n'écoute. */
    DepotDeFichiersSftp.Acces accesInjoignable(String repertoire) {
        return new DepotDeFichiersSftp.Acces("127.0.0.1", 1, UTILISATEUR, Optional.empty(),
                Optional.of(MOT_DE_PASSE), empreinte, "/" + repertoire, Duration.ofSeconds(2));
    }

    Path racine() {
        return racine;
    }

    @Override
    public void close() throws IOException {
        serveur.stop(true);
    }
}
