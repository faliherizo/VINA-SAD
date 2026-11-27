package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.util.Optional;

/**
 * Un point d'un graphique (critère 11.3, ADR-0139) : l'étiquette de son groupe et la valeur mesurée.
 *
 * @param etiquette la valeur de la colonne regroupée — vide pour un indicateur, pour la part « autres » ou pour les
 *                  lignes sans valeur dans cette colonne
 * @param valeur    un nombre, ou vide quand l'agrégat ne porte sur aucune valeur (moyenne d'aucune ligne)
 * @param autres    vrai pour la part qui réunit les petits groupes d'un anneau
 */
public record PointDeGraphique(Cellule etiquette, Cellule valeur, boolean autres) {

    public PointDeGraphique {
        if (etiquette == null) {
            throw new RegleMetierViolee("refus.domaine.analytique.point-sans-etiquette",
                    "Un point de graphique porte l'étiquette de son groupe, même vide.");
        }
        if (!(valeur instanceof Cellule.Nombre) && !(valeur instanceof Cellule.Vide)) {
            throw new RegleMetierViolee("refus.domaine.analytique.point-non-numerique",
                    "La valeur d'un point de graphique est un nombre, ou vide.");
        }
    }

    public static PointDeGraphique de(Cellule etiquette, BigDecimal valeur) {
        return new PointDeGraphique(etiquette, valeur == null ? new Cellule.Vide() : new Cellule.Nombre(valeur), false);
    }

    public Optional<BigDecimal> nombre() {
        return valeur instanceof Cellule.Nombre nombre ? Optional.of(nombre.valeur()) : Optional.empty();
    }
}
