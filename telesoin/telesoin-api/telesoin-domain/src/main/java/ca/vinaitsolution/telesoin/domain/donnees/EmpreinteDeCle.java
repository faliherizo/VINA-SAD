package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Empreinte OpenPGP d'une clé publique (RFC 4880 § 12.2; RFC 9580 § 5.5.4), en hexadécimal majuscule : celle que
 * l'organisme lit avec {@code gpg --fingerprint} pour reconnaître sa clé.
 *
 * <p>40 signes pour une clé de version 4, 64 pour une clé de version 6.
 */
public record EmpreinteDeCle(String valeur) {

    private static final Pattern HEXADECIMAL = Pattern.compile("[0-9A-F]{40}|[0-9A-F]{64}");

    public EmpreinteDeCle {
        if (valeur == null || !HEXADECIMAL.matcher(valeur).matches()) {
            throw new RegleMetierViolee("refus.domaine.donnees.empreinte-cle-openpgp-compte-40-64-signes",
                    "L'empreinte d'une clé OpenPGP compte 40 ou 64 signes hexadécimaux.");
        }
    }

    @Override
    public String toString() {
        return valeur;
    }
}
