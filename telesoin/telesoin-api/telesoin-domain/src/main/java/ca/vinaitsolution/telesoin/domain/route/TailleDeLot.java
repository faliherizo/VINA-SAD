package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le nombre de routes qu'une reprise des tracés examine à chaque passage (ADR-0144) : borné, pour que le moteur
 * d'itinéraires ne soit jamais sollicité sans limite, et qu'un passage interrompu perde au plus son lot en cours.
 */
public record TailleDeLot(int valeur) {

    public static final int MAXIMUM = 1000;
    public static final TailleDeLot PAR_DEFAUT = new TailleDeLot(100);

    public TailleDeLot {
        if (valeur < 1 || valeur > MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.route.taille-de-lot-bornee",
                    "Un lot de reprise des tracés compte de 1 à 1000 routes.");
        }
    }
}
