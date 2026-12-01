package ca.vinaitsolution.telesoin.domain.usager;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * L'empreinte SHA-256 d'un fichier ou d'une évaluation du RSIPA (ADR-0177) : elle les désigne sans les conserver, et
 * rend un second versement du même contenu sans effet.
 */
final class EmpreinteRsipa {

    private EmpreinteRsipa() {
    }

    static String de(byte[] octets) {
        return condenser("SHA-256", octets);
    }

    /** L'algorithme est un paramètre, comme dans {@code FichierDeFacture} : le rattrapage reste atteignable. */
    static String condenser(String algorithme, byte[] octets) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme).digest(octets));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException("L'algorithme « %s » devrait être disponible.".formatted(algorithme),
                    absent);
        }
    }
}
