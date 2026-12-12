package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * L'empreinte SHA-256 d'un secret d'invitation, seule conservée en base (US-642, ADR-0244) : qui lit la base ne
 * retrouve ni le jeton ni le code de remise.
 *
 * @param hexadecimal les 64 caractères hexadécimaux de l'empreinte
 */
public record EmpreinteDeSecret(String hexadecimal) {

    private static final Pattern FORME = Pattern.compile("[0-9a-f]{64}");

    public EmpreinteDeSecret {
        if (hexadecimal == null || !FORME.matcher(hexadecimal).matches()) {
            throw new RegleMetierViolee("refus.domaine.usager.empreinte-d-invitation-mal-formee",
                    "L'empreinte d'un secret d'invitation compte 64 caractères hexadécimaux.");
        }
    }

    /** L'empreinte de ce texte. */
    public static EmpreinteDeSecret de(String texte) {
        return new EmpreinteDeSecret(condenser("SHA-256", texte));
    }

    /** Vrai si ce texte a cette empreinte; la comparaison prend le même temps, juste ou non. */
    public boolean correspondA(String texte) {
        return MessageDigest.isEqual(hexadecimal.getBytes(StandardCharsets.US_ASCII),
                de(texte).hexadecimal().getBytes(StandardCharsets.US_ASCII));
    }

    /** L'algorithme est un paramètre, comme dans {@code EmpreinteRsipa} : le rattrapage reste atteignable. */
    static String condenser(String algorithme, String texte) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme)
                    .digest(texte.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException("L'algorithme « %s » devrait être disponible.".formatted(algorithme),
                    absent);
        }
    }
}
