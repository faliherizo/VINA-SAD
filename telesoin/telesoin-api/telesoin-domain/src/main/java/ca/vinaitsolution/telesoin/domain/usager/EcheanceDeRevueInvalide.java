package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * L'échéance de revue d'une représentation tombe après le jour du geste, et au plus 60 mois plus tard (US-646).
 */
public class EcheanceDeRevueInvalide extends RegleMetierViolee {

    public EcheanceDeRevueInvalide() {
        super("refus.domaine.usager.echeance-de-revue-invalide",
                "L'échéance de revue tombe après aujourd'hui et au plus cinq ans plus tard.");
    }
}
