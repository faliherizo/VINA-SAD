package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * L'empreinte SHA-256 du contenu canonique d'un document, en hexadécimal (ADR-0041).
 *
 * <p>Elle lie la signature au contenu signé : un contenu dont l'empreinte diffère n'est plus celui
 * qui a été signé. Le calcul est une fonction pure du JDK, sans entrée-sortie : il appartient au
 * domaine.
 */
public record EmpreinteDuContenu(String hex) {

    /** Exigé de toute plateforme Java conforme — le choix n'est pas configurable. */
    private static final String ALGORITHME = "SHA-256";

    private static final Pattern HEXADECIMAL = Pattern.compile("[0-9a-f]{64}");

    public EmpreinteDuContenu {
        if (hex == null || !HEXADECIMAL.matcher(hex).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.empreinte-sha-256-compte-64-chiffres-hexadecimaux",
                    "Une empreinte SHA-256 compte 64 chiffres hexadécimaux minuscules.");
        }
    }

    /** L'empreinte de ce contenu, encodé en UTF-8. */
    public static EmpreinteDuContenu de(String contenuCanonique) {
        if (contenuCanonique == null || contenuCanonique.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.signature.document-sans-contenu-signe",
                    "Un document sans contenu ne se signe pas.");
        }
        return new EmpreinteDuContenu(condenser(ALGORITHME, contenuCanonique));
    }

    /**
     * Condensat hexadécimal par l'algorithme nommé. L'algorithme est un paramètre pour la même raison
     * que dans {@code Pseudonyme} : le rattrapage, imposé par {@code MessageDigest.getInstance}, devient
     * atteignable par un essai au lieu d'être un chemin que personne n'a vu fonctionner.
     */
    static String condenser(String algorithme, String donnees) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme)
                    .digest(donnees.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException("L'algorithme « %s » devrait être disponible.".formatted(algorithme),
                    absent);
        }
    }
}
