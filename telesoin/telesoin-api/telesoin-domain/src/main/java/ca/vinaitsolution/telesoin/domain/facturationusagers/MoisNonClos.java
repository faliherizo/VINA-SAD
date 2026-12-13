package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Un avoir corrige un mois clos; un mois ouvert se corrige à la source (US-630, ADR-0250). */
public class MoisNonClos extends RegleMetierViolee {

    public MoisNonClos(MoisDeFacturation mois) {
        super("refus.domaine.facturationusagers.mois-non-clos",
                "Le mois {{mois}} n'est pas clos : un avoir ne corrige qu'un mois clos.",
                ParametreDeRefus.texte("mois", mois.toString()));
    }
}
