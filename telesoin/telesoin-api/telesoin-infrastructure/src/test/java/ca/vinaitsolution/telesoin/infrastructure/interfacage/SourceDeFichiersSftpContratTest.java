package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import ca.vinaitsolution.telesoin.application.interfacage.ContratDeLaSourceDeFichiers;
import ca.vinaitsolution.telesoin.domain.interfacage.SourceDeFichiers;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;

/** Le contrat de la source de fichiers joué contre la source SFTP, sur un serveur SFTP embarqué (US-651). */
@DisplayName("Réception SFTP sur serveur embarqué — contrat du port (critère 19.8, ADR-0112, US-651)")
class SourceDeFichiersSftpContratTest extends ContratDeLaSourceDeFichiers {

    @TempDir Path racine;
    @TempDir Path cles;
    private ServeurSftpEmbarque serveur;

    @BeforeEach
    void demarrer() {
        serveur = new ServeurSftpEmbarque(racine, cles);
    }

    @AfterEach
    void arreter() throws IOException {
        serveur.close();
    }

    @Override
    protected SourceDeFichiers source() {
        return new SourceDeFichiersSftp(serveur.acces("sortant"));
    }

    @Override
    protected void deposer(String nom, byte[] contenu) {
        try {
            Files.createDirectories(racine.resolve("sortant"));
            Files.write(racine.resolve("sortant").resolve(nom), contenu);
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
    }
}
