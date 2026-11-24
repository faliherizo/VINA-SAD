package ca.vinaitsolution.telesoin.domain.conservation;

import java.util.EnumSet;
import java.util.Set;

/**
 * Ce que la plateforme sait épurer selon une catégorie du calendrier (Devis 16.19, ADR-0036).
 *
 * <p>Une catégorie de conservation est une valeur du référentiel de l'établissement; elle se rattache
 * à l'un de ces objets par son attribut {@link CategorieDeConservation#ATTRIBUT_OBJET}. Chaque objet
 * désigne un traitement codé — la destruction du dossier d'un usager par le moteur de destruction,
 * l'épuration du journal d'utilisation sous ancrage de sa chaîne, l'effacement ciblé des pièces jointes
 * d'une catégorie (ADR-0091) — et dit les points de départ que le code sait dater pour lui.
 */
public enum ObjetConserve {

    DOSSIER_DE_L_USAGER("Dossier de l'usager", EnumSet.of(PointDeDepart.INSCRIPTION, PointDeDepart.DERNIERE_ACTIVITE,
            PointDeDepart.FIN_DU_DERNIER_EPISODE)),
    JOURNAL_D_UTILISATION("Journal d'utilisation", EnumSet.of(PointDeDepart.DATE_DE_L_ENTREE)),
    /**
     * Les pièces jointes d'une catégorie documentaire (critère 3.7, ADR-0061), à l'intérieur du dossier : seules
     * elles s'effacent, par la destruction ciblée de l'ADR-0091; le reste du dossier demeure.
     */
    PIECES_JOINTES("Pièces jointes d'une catégorie documentaire", EnumSet.of(PointDeDepart.DATE_DU_DEPOT));

    private final String libelle;
    private final Set<PointDeDepart> pointsDeDepart;

    ObjetConserve(String libelle, Set<PointDeDepart> pointsDeDepart) {
        this.libelle = libelle;
        this.pointsDeDepart = pointsDeDepart;
    }

    public String libelle() {
        return libelle;
    }

    /** Les points de départ que le code sait dater pour cet objet. */
    public Set<PointDeDepart> pointsDeDepartAdmis() {
        return EnumSet.copyOf(pointsDeDepart);
    }
}
