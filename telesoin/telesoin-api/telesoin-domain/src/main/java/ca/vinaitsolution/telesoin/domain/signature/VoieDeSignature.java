package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * La voie de signature qu'un établissement retient pour un usage (US-636, ADR-0242) : le code d'un fournisseur
 * (« interne », « vinasign »), ou « plateforme » — s'en remettre à la configuration de l'environnement, comme avant que
 * le paramètre existe.
 */
public record VoieDeSignature(String code) {

    private static final Pattern CODE = Pattern.compile("[a-z][a-z0-9-]{1,29}");

    /** S'en remettre à la configuration de la plateforme : le défaut du paramètre. */
    public static final VoieDeSignature SELON_LA_PLATEFORME = new VoieDeSignature("plateforme");
    /** La signature authentifiée interne : toujours offerte, sans fournisseur tiers. */
    public static final VoieDeSignature INTERNE = new VoieDeSignature("interne");

    public VoieDeSignature {
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.voie-invalide",
                    "Voie de signature invalide (code de fournisseur attendu).");
        }
    }

    public boolean estSelonLaPlateforme() {
        return equals(SELON_LA_PLATEFORME);
    }

    public boolean estInterne() {
        return equals(INTERNE);
    }
}
