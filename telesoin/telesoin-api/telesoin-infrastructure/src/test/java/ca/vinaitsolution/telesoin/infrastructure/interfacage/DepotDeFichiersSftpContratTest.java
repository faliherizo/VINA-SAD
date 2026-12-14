package ca.vinaitsolution.telesoin.infrastructure.interfacage;

import ca.vinaitsolution.telesoin.application.interfacage.ContratDuDepotDeFichiers;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotDeFichiers;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.io.TempDir;

/** Le contrat du dépôt de fichiers joué contre le dépôt SFTP, sur un serveur SFTP embarqué (US-651). */
@DisplayName("Dépôt SFTP sur serveur embarqué — contrat du port (critère 19.3, ADR-0064, US-651)")
class DepotDeFichiersSftpContratTest extends ContratDuDepotDeFichiers {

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
    protected DepotDeFichiers depot() {
        return new DepotDeFichiersSftp(serveur.acces("depot"));
    }

    @Override
    protected DepotDeFichiers depotInjoignable() {
        return new DepotDeFichiersSftp(serveur.accesInjoignable("depot"));
    }

    @Override
    protected Optional<byte[]> recu(String nom) {
        Path fichier = racine.resolve("depot").resolve(nom);
        try {
            return Files.isRegularFile(fichier) ? Optional.of(Files.readAllBytes(fichier)) : Optional.empty();
        } catch (IOException illisible) {
            throw new UncheckedIOException(illisible);
        }
    }
}
