package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Un relevé sans montant ne se clôt pas (US-630, ADR-0250) : modèle de licence par utilisateur, ou coût de l'année
 * absent de la grille.
 */
public class ReleveNonFacturable extends RegleMetierViolee {

    public ReleveNonFacturable(MoisDeFacturation mois) {
        super("refus.domaine.facturationusagers.releve-non-facturable",
                "Le relevé de {{mois}} ne porte pas de montant : le contrat suit le modèle par utilisateur, ou la "
                        + "grille n'a pas les coûts court terme et long terme de cette année du contrat.",
                ParametreDeRefus.texte("mois", mois.toString()));
    }
}
