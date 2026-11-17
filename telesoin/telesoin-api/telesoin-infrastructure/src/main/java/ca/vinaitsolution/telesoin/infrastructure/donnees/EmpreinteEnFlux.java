package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Laisse passer les octets vers leur destination en calculant, au passage, leur empreinte SHA-256
 * et leur nombre.
 *
 * <p>L'empreinte est celle des octets réellement écrits, non d'une copie : c'est ce qui permet à
 * l'organisme de la recalculer sur le fichier reçu et d'obtenir la même. Fermer ce flux ne ferme
 * pas sa destination : chaque fichier de l'archive en a un, et fermer le premier fermerait l'archive.
 */
final class EmpreinteEnFlux extends FilterOutputStream {

    private final MessageDigest condensat;
    private long octets;

    EmpreinteEnFlux(OutputStream destination) {
        this(destination, "SHA-256");
    }

    /*
     * L'algorithme est un paramètre pour une seule raison, comme dans EmpreinteSha256 : le
     * rattrapage imposé par MessageDigest devient atteignable par un essai.
     */
    EmpreinteEnFlux(OutputStream destination, String algorithme) {
        super(destination);
        this.condensat = condensat(algorithme);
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

    long octets() {
        return octets;
    }

    /** Clôt le calcul : à n'appeler qu'une fois le dernier octet écrit. */
    Empreinte empreinte() {
        return new Empreinte(HexFormat.of().formatHex(condensat.digest()));
    }

    private static MessageDigest condensat(String algorithme) {
        try {
            return MessageDigest.getInstance(algorithme);
        } catch (NoSuchAlgorithmException absent) {
            // Toute JVM conforme fournit SHA-256 : son absence est une installation défectueuse.
            throw new IllegalStateException("L'algorithme « %s » devrait être disponible.".formatted(algorithme),
                    absent);
        }
    }
}
