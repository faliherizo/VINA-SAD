package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Un mois entièrement hors de la période du contrat, options comprises, n'a pas de relevé (US-630, ADR-0250). */
public class MoisHorsContrat extends RegleMetierViolee {

    public MoisHorsContrat(MoisDeFacturation mois) {
        super("refus.domaine.facturationusagers.mois-hors-contrat",
                "Le mois {{mois}} est hors de la période du contrat.",
                ParametreDeRefus.texte("mois", mois.toString()));
    }
}
