package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Le niveau d'authentification exigé du signataire d'une signature personnelle (ADR-0126) : un code du référentiel du
 * fournisseur ({@code niveau-authentification} chez VinaSign — « simple », « renforce », « avance »). Le niveau se
 * choisit par configuration de l'établissement; le point ambigu 4.8 (D-04) dira lequel l'organisme exige.
 */
public record NiveauDeSignature(String code) {

    private static final Pattern CODE = Pattern.compile("[a-z][a-z0-9-]{1,29}");

    /** Lien et consentement, sans seconde preuve. */
    public static final NiveauDeSignature SIMPLE = new NiveauDeSignature("simple");
    /** Seconde preuve récente (otp, hwk ou mfa) : le défaut, tant que D-04 reste ouverte. */
    public static final NiveauDeSignature RENFORCE = new NiveauDeSignature("renforce");

    public NiveauDeSignature {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.niveau-invalide",
                    "Niveau de signature invalide (code du référentiel du fournisseur attendu).");
        }
    }
}
