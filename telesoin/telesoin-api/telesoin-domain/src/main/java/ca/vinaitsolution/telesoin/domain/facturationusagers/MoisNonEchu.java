package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Un mois ne se clôt qu'une fois écoulé, au calendrier de l'établissement (US-630, ADR-0250). */
public class MoisNonEchu extends RegleMetierViolee {

    public MoisNonEchu(MoisDeFacturation mois) {
        super("refus.domaine.facturationusagers.mois-non-echu",
                "Le mois {{mois}} n'est pas écoulé : il se clôt à partir du premier jour du mois suivant.",
                ParametreDeRefus.texte("mois", mois.toString()));
    }
}
