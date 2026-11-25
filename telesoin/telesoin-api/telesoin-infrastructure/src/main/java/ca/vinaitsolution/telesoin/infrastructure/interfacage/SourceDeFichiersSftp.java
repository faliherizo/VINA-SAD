package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import ca.vinaitsolution.telesoin.domain.interfacage.SourceDeFichiers;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.session.ClientSession;
import org.apache.sshd.common.config.keys.KeyUtils;
import org.apache.sshd.common.digest.BuiltinDigests;
import org.apache.sshd.common.keyprovider.FileKeyPairProvider;
import org.apache.sshd.sftp.client.SftpClient;
import org.apache.sshd.sftp.client.SftpClientFactory;

/**
 * Réception de fichiers par SFTP (critère 19.8, ADR-0112), avec les mêmes accès que le dépôt (ADR-0064) : empreinte
 * SHA-256 de la clé d'hôte exigée, clé privée ou mot de passe. Les fichiers {@code .tsi} du répertoire sont reçus dans
 * l'ordre de leur nom; un fichier reçu est déplacé dans le sous-répertoire {@code recus}.
 */
public class SourceDeFichiersSftp implements SourceDeFichiers {

    static final String RECUS = "recus";
    private final DepotDeFichiersSftp.Acces acces;

    /** @param acces le répertoire d'{@code acces} est celui où I-CLSC dépose ses lots */
    public SourceDeFichiersSftp(DepotDeFichiersSftp.Acces acces) {
        this.acces = acces;
    }

    @Override
    public List<String> aRecevoir() {
        return session(sftp -> {
            List<String> noms = new ArrayList<>();
            for (SftpClient.DirEntry entree : sftp.readDir(acces.repertoire())) {
                if (entree.getFilename().endsWith(".tsi") && entree.getAttributes().isRegularFile()) {
                    noms.add(entree.getFilename());
                }
            }
            return noms.stream().sorted().toList();
        });
    }

    @Override
    public byte[] lire(String nom) {
        return session(sftp -> {
            try (InputStream entree = sftp.read(acces.repertoire() + "/" + nom)) {
                return entree.readAllBytes();
            }
        });
    }

    @Override
    public void classer(String nom) {
        session(sftp -> {
            String recus = acces.repertoire() + "/" + RECUS;
            boolean existe = false;
            for (SftpClient.DirEntry entree : sftp.readDir(acces.repertoire())) {
                existe |= RECUS.equals(entree.getFilename());
            }
            if (!existe) {
                sftp.mkdir(recus);
            }
            sftp.rename(acces.repertoire() + "/" + nom, recus + "/" + nom, SftpClient.CopyMode.Overwrite);
            return null;
        });
    }

    /** Un geste SFTP, sur une session ouverte puis fermée. */
    @FunctionalInterface
    interface Geste<T> {
        T faire(SftpClient sftp) throws IOException;
    }

    private <T> T session(Geste<T> geste) {
        try (SshClient client = SshClient.setUpDefaultClient()) {
            client.setServerKeyVerifier((session, adresse, cle) ->
                    KeyUtils.getFingerPrint(BuiltinDigests.sha256, cle).equals(acces.empreinteDeLHote()));
            client.start();
            try (ClientSession session = client.connect(acces.utilisateur(), acces.hote(), acces.port())
                    .verify(acces.delai()).getSession()) {
                acces.motDePasse().ifPresent(session::addPasswordIdentity);
                acces.clePrivee().ifPresent(cle -> session.setKeyIdentityProvider(new FileKeyPairProvider(cle)));
                session.auth().verify(acces.delai());
                try (SftpClient sftp = SftpClientFactory.instance().createSftpClient(session)) {
                    return geste.faire(sftp);
                }
            }
        } catch (IOException echec) {
            throw new IllegalStateException("Réception SFTP impossible chez " + acces.hote() + " ("
                    + echec.getClass().getSimpleName() + ").", echec);
        }
    }

    /** Sans serveur configuré : rien à recevoir. */
    public static SourceDeFichiers aucune() {
        return new SourceDeFichiers() {
            @Override
            public List<String> aRecevoir() {
                return List.of();
            }

            @Override
            public byte[] lire(String nom) {
                throw new IllegalStateException("Aucun serveur de réception n'est configuré.");
            }

            @Override
            public void classer(String nom) {
                throw new IllegalStateException("Aucun serveur de réception n'est configuré.");
            }
        };
    }
}
