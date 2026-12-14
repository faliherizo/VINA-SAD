package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une inaptitude est déjà consignée à la fiche et n'est pas levée (US-646) : elle ne se consigne pas deux fois.
 */
public class InaptitudeDejaConsignee extends RegleMetierViolee {

    public InaptitudeDejaConsignee() {
        super("refus.domaine.usager.inaptitude-deja-consignee",
                "Une inaptitude est déjà consignée à la fiche.");
    }
}
