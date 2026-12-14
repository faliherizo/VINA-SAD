package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Il n'y a aucune inaptitude à lever à la fiche (US-646).
 */
public class AucuneInaptitudeEnVigueur extends RegleMetierViolee {

    public AucuneInaptitudeEnVigueur() {
        super("refus.domaine.usager.aucune-inaptitude-en-vigueur",
                "Aucune inaptitude n'est consignée à la fiche.");
    }
}
