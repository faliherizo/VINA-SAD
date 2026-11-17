package ca.vinaitsolution.telesoin.infrastructure.securite;

/**
 * Base32 selon la RFC 4648, sans remplissage.
 *
 * <p>C'est l'alphabet que lisent les applications d'authentification et que porte l'adresse
 * {@code otpauth://}. Le secret y voyage à la main ou par code graphique : d'où l'absence de
 * caractères ambigus dans l'alphabet — ni 0, ni 1, ni 8 — qui se confondraient avec O, I et B sur
 * un écran de téléphone.
 */
final class Base32 {

    private static final String ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";

    private Base32() {
    }

    static String encoder(byte[] octets) {
        StringBuilder sortie = new StringBuilder();
        int tampon = 0;
        int bits = 0;

        for (byte octet : octets) {
            tampon = (tampon << 8) | (octet & 0xFF);
            bits += 8;
            while (bits >= 5) {
                sortie.append(ALPHABET.charAt((tampon >> (bits - 5)) & 0x1F));
                bits -= 5;
            }
        }
        if (bits > 0) {
            sortie.append(ALPHABET.charAt((tampon << (5 - bits)) & 0x1F));
        }
        return sortie.toString();
    }

    static byte[] decoder(String texte) {
        String propre = texte.replaceAll("[\\s=]", "").toUpperCase();
        int tampon = 0;
        int bits = 0;
        byte[] sortie = new byte[propre.length() * 5 / 8];
        int rang = 0;

        for (char caractere : propre.toCharArray()) {
            int valeur = ALPHABET.indexOf(caractere);
            if (valeur < 0) {
                throw new IllegalArgumentException(
                        "Caractère hors de l'alphabet Base32 : " + caractere);
            }
            tampon = (tampon << 5) | valeur;
            bits += 5;
            if (bits >= 8) {
                sortie[rang++] = (byte) ((tampon >> (bits - 8)) & 0xFF);
                bits -= 8;
            }
        }
        return sortie;
    }
}
