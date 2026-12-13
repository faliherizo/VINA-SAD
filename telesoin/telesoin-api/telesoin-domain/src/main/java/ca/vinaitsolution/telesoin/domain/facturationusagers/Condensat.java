package ca.vinaitsolution.telesoin.domain.facturationusagers;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/** Le condensat SHA-256 d'un texte, en hexadécimal minuscule : fonction pure du JDK, sans entrée-sortie. */
final class Condensat {

    static final String SHA_256 = "SHA-256";

    private Condensat() {
    }

    static String sha256(String texte) {
        return par(SHA_256, texte);
    }

    /*
     * L'algorithme est un paramètre pour la raison que donne EmpreinteDuContenu : le rattrapage qu'impose
     * MessageDigest.getInstance devient atteignable par un essai.
     */
    static String par(String algorithme, String texte) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme)
                    .digest(texte.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException("L'algorithme « %s » devrait être disponible.".formatted(algorithme),
                    absent);
        }
    }
}
