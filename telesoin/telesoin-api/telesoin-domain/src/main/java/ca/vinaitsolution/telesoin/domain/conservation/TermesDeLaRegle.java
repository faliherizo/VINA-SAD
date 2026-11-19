package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;

/**
 * Ce que dit une version d'une règle du calendrier : combien de temps, à partir de quoi, depuis
 * quand, et sur la foi de quel calendrier approuvé.
 *
 * @param referenceDApprobation référence du calendrier de conservation approuvé dont la règle est tirée
 *                              (numéro de règle, date d'approbation) : la plateforme applique un
 *                              calendrier, elle ne l'écrit pas
 */
public record TermesDeLaRegle(DureeDeConservation duree, PointDeDepart pointDeDepart, LocalDate enVigueurLe,
                              String referenceDApprobation) {

    public static final int LONGUEUR_DE_LA_REFERENCE = 300;

    public TermesDeLaRegle {
        if (duree == null || pointDeDepart == null || enVigueurLe == null) {
            throw new RegleMetierViolee("Une règle de conservation porte sa durée, son point de départ et sa date "
                    + "d'entrée en vigueur.");
        }
        if (referenceDApprobation == null || referenceDApprobation.isBlank()) {
            throw new RegleMetierViolee("Indiquez la référence du calendrier approuvé dont la règle est tirée.");
        }
        referenceDApprobation = referenceDApprobation.strip();
        if (referenceDApprobation.length() > LONGUEUR_DE_LA_REFERENCE) {
            throw new RegleMetierViolee("La référence d'approbation ne dépasse pas %d caractères."
                    .formatted(LONGUEUR_DE_LA_REFERENCE));
        }
    }
}
