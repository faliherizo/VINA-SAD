package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;

/**
 * Ce que dit une version d'une règle du calendrier : combien de temps, à partir de quoi, depuis
 * quand, sur la foi de quel calendrier approuvé, et ce qui se fait à l'échéance.
 *
 * @param referenceDApprobation référence du calendrier de conservation approuvé dont la règle est tirée
 *                              (numéro de règle, date d'approbation) : la plateforme applique un
 *                              calendrier, elle ne l'écrit pas
 * @param aLEcheance            détruire ou archiver (ADR-0092)
 */
public record TermesDeLaRegle(DureeDeConservation duree, PointDeDepart pointDeDepart, LocalDate enVigueurLe,
                              String referenceDApprobation, ActionALEcheance aLEcheance) {

    public static final int LONGUEUR_DE_LA_REFERENCE = 300;

    public TermesDeLaRegle {
        if (duree == null || pointDeDepart == null || enVigueurLe == null || aLEcheance == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.regle-conservation-porte-duree-point-depart-date",
                    "Une règle de conservation porte sa durée, son point de départ, sa date "
                    + "d'entrée en vigueur et ce qui se fait à l'échéance.");
        }
        if (referenceDApprobation == null || referenceDApprobation.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.conservation.indiquez-reference-calendrier-approuve-dont-regle-tiree",
                    "Indiquez la référence du calendrier approuvé dont la règle est tirée.");
        }
        referenceDApprobation = referenceDApprobation.strip();
        if (referenceDApprobation.length() > LONGUEUR_DE_LA_REFERENCE) {
            throw new RegleMetierViolee("refus.domaine.conservation.reference-approbation-depasse-caracteres",
                    "La référence d'approbation ne dépasse pas {{longueurDeLaReference}} caractères.",
                    ParametreDeRefus.texte("longueurDeLaReference", String.valueOf(LONGUEUR_DE_LA_REFERENCE)));
        }
    }

    /** Une règle qui détruit à l'échéance, comme avant l'archivage. */
    public TermesDeLaRegle(DureeDeConservation duree, PointDeDepart pointDeDepart, LocalDate enVigueurLe,
                           String referenceDApprobation) {
        this(duree, pointDeDepart, enVigueurLe, referenceDApprobation, ActionALEcheance.DETRUIRE);
    }
}
