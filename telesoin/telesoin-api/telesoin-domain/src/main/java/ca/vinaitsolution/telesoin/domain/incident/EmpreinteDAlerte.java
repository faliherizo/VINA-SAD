package ca.vinaitsolution.telesoin.domain.incident;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * L'empreinte d'une alerte (ADR-0100) : l'identité que la supervision calcule sur ses étiquettes — la même règle sur
 * la même instance garde la même empreinte d'une notification à l'autre. Alertmanager la rend en hexadécimal.
 */
public record EmpreinteDAlerte(String valeur) {

    private static final Pattern FORME = Pattern.compile("[0-9A-Za-z]{1,64}");

    public EmpreinteDAlerte {
        if (valeur == null || !FORME.matcher(valeur).matches()) {
            throw new RegleMetierViolee("refus.domaine.incident.empreinte-alerte-compte-1-64-lettres-chiffres",
                    "L'empreinte d'une alerte compte de 1 à 64 lettres ou chiffres.");
        }
    }
}
