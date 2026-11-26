package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import javax.crypto.Cipher;
import javax.crypto.CipherInputStream;
import javax.crypto.CipherOutputStream;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * L'archive d'un dossier, écrite hors du tas : un fichier temporaire <strong>chiffré sous une clé éphémère</strong>
 * (AES-256 en mode compteur), tenue en mémoire le temps de la remise seulement (ADR-0130).
 *
 * <p>Pourquoi un fichier : un dossier complet porte ses pièces jointes, et son archive peut dépasser ce qu'un tableau
 * d'octets tient sans mettre la mémoire du serveur en péril. Pourquoi chiffré : le fichier contient des renseignements
 * de santé en clair; la clé ne quitte pas la mémoire, et le fichier est effacé une fois remis — une copie oubliée par
 * une panne reste illisible. Le mode compteur se lit en flux, sans tenir le contenu pour l'authentifier : l'intégrité
 * de ce que la personne reçoit est attestée par l'empreinte SHA-256 du clair, calculée à l'écriture.
 */
final class ArchiveTemporaire implements PaquetDuDossier.Contenu {

    static final String CHIFFREMENT = "AES/CTR/NoPadding";

    /** Ce qui écrit le contenu de l'archive; le flux reçu ne se ferme pas, l'archive s'en charge. */
    @FunctionalInterface
    interface Redaction {
        void ecrire(OutputStream sortie) throws IOException;
    }

    private final Path fichier;
    private final SecretKeySpec cle;
    private final IvParameterSpec vecteur;
    private final String algorithme;
    private long taille;

    private ArchiveTemporaire(Path fichier, SecretKeySpec cle, IvParameterSpec vecteur, String algorithme) {
        this.fichier = fichier;
        this.cle = cle;
        this.vecteur = vecteur;
        this.algorithme = algorithme;
    }

    /** Écrit l'archive dans le dossier temporaire du système, et rend le paquet qui la porte. */
    static PaquetDuDossier produire(String nomDeFichier, Redaction redaction) {
        return produire(nomDeFichier, redaction, Path.of(System.getProperty("java.io.tmpdir")), CHIFFREMENT);
    }

    /*
     * Le dossier et l'algorithme sont des paramètres pour les essais : vérifier l'effacement, et rendre atteignable le
     * rattrapage imposé par l'API de chiffrement.
     */
    static PaquetDuDossier produire(String nomDeFichier, Redaction redaction, Path dossier, String algorithme) {
        ArchiveTemporaire archive = creer(dossier, algorithme);
        try {
            String empreinte = archive.ecrire(redaction);
            return new PaquetDuDossier(nomDeFichier, archive, empreinte);
        } catch (IOException echec) {
            archive.liberer();
            throw new UncheckedIOException("Archive du dossier impossible à écrire.", echec);
        } catch (RuntimeException echec) {
            archive.liberer();
            throw echec;
        }
    }

    private static ArchiveTemporaire creer(Path dossier, String algorithme) {
        SecureRandom alea = new SecureRandom();
        byte[] cle = new byte[32];
        byte[] vecteur = new byte[16];
        alea.nextBytes(cle);
        alea.nextBytes(vecteur);
        try {
            Path fichier = FileSystems.getDefault().supportedFileAttributeViews().contains("posix")
                    ? Files.createTempFile(dossier, "telesoin-dossier-", ".chiffre",
                            PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
                    : Files.createTempFile(dossier, "telesoin-dossier-", ".chiffre");
            return new ArchiveTemporaire(fichier, new SecretKeySpec(cle, "AES"), new IvParameterSpec(vecteur),
                    algorithme);
        } catch (IOException echec) {
            throw new UncheckedIOException("Fichier temporaire de l'archive impossible à créer.", echec);
        }
    }

    private String ecrire(Redaction redaction) throws IOException {
        MessageDigest condensat = PaquetDuDossierZip.condensat("SHA-256");
        Cipher chiffreur = chiffreur(Cipher.ENCRYPT_MODE);
        try (OutputStream chiffre = new CipherOutputStream(Files.newOutputStream(fichier), chiffreur)) {
            Comptage clair = new Comptage(chiffre, condensat);
            redaction.ecrire(clair);
            clair.flush();
            taille = clair.octets;
        }
        return HexFormat.of().formatHex(condensat.digest());
    }

    @Override
    public long taille() {
        return taille;
    }

    @Override
    public InputStream ouvrir() throws IOException {
        return new CipherInputStream(Files.newInputStream(fichier), chiffreur(Cipher.DECRYPT_MODE));
    }

    @Override
    public void liberer() {
        try {
            Files.deleteIfExists(fichier);
        } catch (IOException echec) {
            // Un effacement manqué laisse un fichier chiffré sous une clé perdue : illisible, il ne fuit rien.
            throw new UncheckedIOException("Fichier temporaire de l'archive impossible à effacer.", echec);
        }
    }

    Path fichier() {
        return fichier;
    }

    private Cipher chiffreur(int mode) {
        try {
            Cipher chiffreur = Cipher.getInstance(algorithme);
            chiffreur.init(mode, cle, vecteur);
            return chiffreur;
        } catch (GeneralSecurityException absent) {
            // Toute JVM conforme fournit AES en mode compteur : son absence est une installation défectueuse.
            throw new IllegalStateException("Chiffrement « %s » indisponible.".formatted(algorithme), absent);
        }
    }

    /** Compte les octets en clair et en calcule l'empreinte; ne ferme pas sa destination. */
    private static final class Comptage extends FilterOutputStream {

        private final MessageDigest condensat;
        private long octets;

        Comptage(OutputStream destination, MessageDigest condensat) {
            super(destination);
            this.condensat = condensat;
        }

        @Override
        public void write(int octet) throws IOException {
            out.write(octet);
            condensat.update((byte) octet);
            octets++;
        }

        @Override
        public void write(byte[] tampon, int debut, int longueur) throws IOException {
            out.write(tampon, debut, longueur);
            condensat.update(tampon, debut, longueur);
            octets += longueur;
        }

        @Override
        public void close() throws IOException {
            flush();
        }
    }
}
