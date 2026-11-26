package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * ADR-0130 — l'archive d'un dossier écrite hors du tas : chiffrée sous une clé éphémère, réservée à son propriétaire,
 * relue autant de fois qu'il le faut, effacée une fois libérée — et jamais laissée derrière une panne.
 */
@DisplayName("Archive temporaire chiffrée du dossier (ADR-0130)")
class ArchiveTemporaireTest {

    private static final byte[] CLAIR = "Dossier de Rita : plaie au talon".getBytes(StandardCharsets.UTF_8);

    @TempDir
    Path dossier;

    private Stream<Path> fichiers() throws IOException {
        return Files.list(dossier);
    }

    @Test
    @DisplayName("écrite chiffrée, propriétaire seul; relue en clair, empreinte et taille du clair; effacée une fois libérée")
    void ecritureRelectureEffacement() throws IOException {
        PaquetDuDossier paquet = ArchiveTemporaire.produire("dossier.zip", sortie -> sortie.write(CLAIR), dossier,
                ArchiveTemporaire.CHIFFREMENT);

        Path fichier = fichiers().findFirst().orElseThrow();
        assertThat(fichier.getFileName().toString()).startsWith("telesoin-dossier-").endsWith(".chiffre");
        assertThat(Files.readAllBytes(fichier)).hasSize(CLAIR.length).isNotEqualTo(CLAIR);
        assertThat(PosixFilePermissions.toString(Files.getPosixFilePermissions(fichier))).isEqualTo("rw-------");
        assertThat(paquet.taille()).isEqualTo(CLAIR.length);
        assertThat(paquet.empreinte()).isEqualTo(PaquetDuDossierZip.sha256(CLAIR));
        try (InputStream flux = paquet.ouvrir()) {
            assertThat(flux.readAllBytes()).isEqualTo(CLAIR);
        }
        assertThat(paquet.octets()).as("relue une seconde fois").isEqualTo(CLAIR);

        paquet.liberer();
        assertThat(fichiers()).isEmpty();
        assertThatThrownBy(paquet::ouvrir).isInstanceOf(IOException.class);
    }

    @Test
    @DisplayName("une rédaction qui échoue, ou vide, ne laisse aucun fichier derrière elle")
    void panneSansReste() throws IOException {
        Path ici = dossier;
        assertThatThrownBy(() -> ArchiveTemporaire.produire("d.zip", sortie -> {
            sortie.write(CLAIR);
            throw new IOException("disque plein");
        }, ici, ArchiveTemporaire.CHIFFREMENT)).isInstanceOf(UncheckedIOException.class);
        assertThatThrownBy(() -> ArchiveTemporaire.produire("d.zip", sortie -> {
            throw new IllegalStateException("rédaction impossible");
        }, ici, ArchiveTemporaire.CHIFFREMENT)).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ArchiveTemporaire.produire("d.zip", sortie -> {
        }, ici, ArchiveTemporaire.CHIFFREMENT)).as("une archive vide n'en est pas une")
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> ArchiveTemporaire.produire("d.zip", sortie -> sortie.write(CLAIR), ici,
                "AES/XYZ/NoPadding")).isInstanceOf(IllegalStateException.class);
        assertThat(fichiers()).isEmpty();
    }

    @Test
    @DisplayName("un dossier temporaire absent, ou un effacement impossible, sont des pannes dites")
    void pannesDuSysteme() throws IOException {
        Path absent = dossier.resolve("absent");
        assertThatThrownBy(() -> ArchiveTemporaire.produire("d.zip", sortie -> sortie.write(CLAIR), absent,
                ArchiveTemporaire.CHIFFREMENT)).isInstanceOf(UncheckedIOException.class);

        PaquetDuDossier paquet = ArchiveTemporaire.produire("d.zip", sortie -> sortie.write(CLAIR), dossier,
                ArchiveTemporaire.CHIFFREMENT);
        Path fichier = fichiers().findFirst().orElseThrow();
        Files.delete(fichier);
        Files.createDirectory(fichier);
        Files.writeString(fichier.resolve("occupe"), "x");
        assertThatThrownBy(paquet::liberer).isInstanceOf(UncheckedIOException.class);
    }

    @Test
    @DisplayName("le producteur par défaut écrit dans le dossier temporaire du système")
    void parDefaut() {
        PaquetDuDossier paquet = ArchiveTemporaire.produire("d.zip", sortie -> sortie.write(CLAIR));
        assertThat(paquet.octets()).isEqualTo(CLAIR);
        paquet.liberer();
    }
}
