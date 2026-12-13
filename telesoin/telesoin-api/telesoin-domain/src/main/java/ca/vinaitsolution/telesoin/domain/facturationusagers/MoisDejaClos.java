package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Un mois clos ne se clôt pas deux fois : il se corrige par un avoir (US-630, ADR-0250). */
public class MoisDejaClos extends RegleMetierViolee {

    public MoisDejaClos(MoisDeFacturation mois) {
        super("refus.domaine.facturationusagers.mois-deja-clos",
                "Le mois {{mois}} est déjà clos : corrigez-le par un avoir.",
                ParametreDeRefus.texte("mois", mois.toString()));
    }
}
