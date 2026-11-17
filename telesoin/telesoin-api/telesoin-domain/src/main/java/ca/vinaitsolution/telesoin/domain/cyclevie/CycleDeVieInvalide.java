package ca.vinaitsolution.telesoin.domain.cyclevie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Une définition de cycle de vie ou une transition demandée viole une règle (DYN-08). */
public class CycleDeVieInvalide extends RegleMetierViolee {

    public CycleDeVieInvalide(String message) {
        super(message);
    }
}
