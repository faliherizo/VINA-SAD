package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/** L'empreinte SHA-256 d'un relevé clos, en hexadécimal (US-630, ADR-0250) : elle fige ses totaux et ses lignes. */
public record EmpreinteDuReleve(String hex) {

    private static final Pattern HEXADECIMAL = Pattern.compile("[0-9a-f]{64}");

    public EmpreinteDuReleve {
        if (hex == null || !HEXADECIMAL.matcher(hex).matches()) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.empreinte-64-chiffres",
                    "Une empreinte de relevé compte 64 chiffres hexadécimaux minuscules.");
        }
    }

    static EmpreinteDuReleve de(String texteCanonique) {
        return new EmpreinteDuReleve(Condensat.sha256(texteCanonique));
    }

    @Override
    public String toString() {
        return hex;
    }
}
