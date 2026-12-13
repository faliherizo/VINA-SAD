package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Les avoirs d'un mois ne dépassent jamais son montant (US-630, ADR-0250). */
public class AvoirExcedentaire extends RegleMetierViolee {

    public AvoirExcedentaire(MoisDeFacturation mois, Montant restant) {
        super("refus.domaine.facturationusagers.avoir-excedentaire",
                "Les avoirs de {{mois}} dépasseraient son montant : {{restant}} $ au plus peuvent encore être déduits.",
                ParametreDeRefus.texte("mois", mois.toString()), ParametreDeRefus.texte("restant", restant.toString()));
    }
}
