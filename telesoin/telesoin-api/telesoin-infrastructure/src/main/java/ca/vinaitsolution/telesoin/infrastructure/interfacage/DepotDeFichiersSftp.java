package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Optional;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.session.ClientSession;
import org.apache.sshd.common.config.keys.KeyUtils;
import org.apache.sshd.common.digest.BuiltinDigests;
import org.apache.sshd.common.keyprovider.FileKeyPairProvider;
import org.apache.sshd.sftp.client.SftpClient;
import org.apache.sshd.sftp.client.SftpClientFactory;

/**
 * Dépôt de fichiers par SFTP (critère 19.3, ADR-0064), client Apache MINA SSHD. Le serveur s'authentifie par
 * l'empreinte SHA-256 de sa clé d'hôte, fixée à la configuration : une autre clé, et rien ne part. Le client
 * s'authentifie par clé privée ou par mot de passe. Le fichier s'écrit sous un nom provisoire, puis est renommé : le
 * destinataire ne voit jamais un fichier à moitié écrit, et un second dépôt sous le même nom remplace le premier.
 */
public class DepotDeFichiersSftp implements DepotDeFichiers {

    private final Acces acces;

    /**
     * Où et comment déposer.
     *
     * @param empreinteDeLHote empreinte SHA-256 de la clé d'hôte, au format d'OpenSSH (« SHA256:… »)
     * @param repertoire       répertoire distant où déposer
     */
    public record Acces(String hote, int port, String utilisateur, Optional<Path> clePrivee,
                        Optional<String> motDePasse, String empreinteDeLHote, String repertoire, Duration delai) {
    }

    public DepotDeFichiersSftp(Acces acces) {
        this.acces = acces;
    }

    @Override
    public void deposer(String nom, byte[] contenu) {
        try (SshClient client = SshClient.setUpDefaultClient()) {
            client.setServerKeyVerifier((session, adresse, cle) ->
                    KeyUtils.getFingerPrint(BuiltinDigests.sha256, cle).equals(acces.empreinteDeLHote()));
            client.start();
            try (ClientSession session = client.connect(acces.utilisateur(), acces.hote(), acces.port())
                    .verify(acces.delai()).getSession()) {
                acces.motDePasse().ifPresent(session::addPasswordIdentity);
                acces.clePrivee().ifPresent(cle -> session.setKeyIdentityProvider(new FileKeyPairProvider(cle)));
                session.auth().verify(acces.delai());
                ecrire(session, nom, contenu);
            }
        } catch (IOException echec) {
            throw new IllegalStateException("Dépôt SFTP impossible chez " + acces.hote() + " ("
                    + echec.getClass().getSimpleName() + ").", echec);
        }
    }

    private void ecrire(ClientSession session, String nom, byte[] contenu) throws IOException {
        String definitif = acces.repertoire() + "/" + nom;
        String provisoire = definitif + ".partiel";
        try (SftpClient sftp = SftpClientFactory.instance().createSftpClient(session)) {
            try (OutputStream sortie = sftp.write(provisoire)) {
                sortie.write(contenu);
            }
            sftp.rename(provisoire, definitif, SftpClient.CopyMode.Overwrite);
        }
    }
}
