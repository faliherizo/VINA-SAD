package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Une vue, une colonne, un filtre ou une définition de rapport que le catalogue analytique refuse (ADR-0098). */
public class RequeteAnalytiqueInvalide extends RegleMetierViolee {

    public RequeteAnalytiqueInvalide(String message) {
        super(message);
    }
}
