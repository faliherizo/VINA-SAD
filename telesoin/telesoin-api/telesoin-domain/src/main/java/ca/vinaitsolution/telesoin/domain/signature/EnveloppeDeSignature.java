package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/** L'enveloppe d'une signature personnelle chez son fournisseur (ADR-0126) : son identifiant, opaque pour Télésoin. */
public record EnveloppeDeSignature(String identifiant) {

    private static final Pattern IDENTIFIANT = Pattern.compile("[A-Za-z0-9-]{8,64}");

    public EnveloppeDeSignature {
        if (identifiant == null || !IDENTIFIANT.matcher(identifiant).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.enveloppe-invalide",
                    "Identifiant d'enveloppe invalide.");
        }
    }
}
