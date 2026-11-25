package ca.vinaitsolution.telesoin.domain.facturation;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;

/** Un fichier de facture reçu (critère 9.1, ADR-0110) : ses octets, et le prestataire qui facture. */
public record FichierDeFacture(UUID prestataire, byte[] octets) {

    /** 2 Mio : dix mille lignes de deux cents caractères. */
    public static final int TAILLE_MAXIMALE = 2 * 1024 * 1024;

    public FichierDeFacture {
        octets = octets == null ? new byte[0] : octets.clone();
    }

    boolean estTropGros() {
        return octets.length > TAILLE_MAXIMALE;
    }

    /** L'empreinte SHA-256 du fichier, qui le désigne sans le conserver. */
    public String empreinte() {
        return condenser("SHA-256");
    }

    /** L'algorithme est un paramètre, comme dans {@code EmpreinteDuContenu} : le rattrapage reste atteignable. */
    String condenser(String algorithme) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme).digest(octets));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException("L'algorithme « %s » devrait être disponible.".formatted(algorithme),
                    absent);
        }
    }
}
