package ca.vinaitsolution.telesoin.domain.referentiel;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** DYN-03 — une déclaration ou une valeur de référentiel viole une règle. */
public class ReferentielInvalide extends RegleMetierViolee {
    public ReferentielInvalide(String message) {
        super(message);
    }
}
