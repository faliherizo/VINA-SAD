package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Les règles d'un établissement pour la confirmation géolocalisée (critère 7.6, ADR-0103) : la tolérance autour du lieu
 * de la prestation, et le pas auquel la distance conservée s'arrondit. Le pas ne descend pas sous
 * {@value #ARRONDI_MINIMAL} m : c'est la minimisation évaluée, qu'un réglage peut renforcer mais pas affaiblir.
 */
public record ReglesDePosition(int toleranceMetres, int arrondiMetres) {

    public static final int TOLERANCE_PAR_DEFAUT = 250;
    public static final int TOLERANCE_MINIMALE = 25;
    public static final int TOLERANCE_MAXIMALE = 5_000;
    public static final int ARRONDI_PAR_DEFAUT = 50;
    public static final int ARRONDI_MINIMAL = 50;
    public static final int ARRONDI_MAXIMAL = 1_000;

    public ReglesDePosition {
        if (toleranceMetres < TOLERANCE_MINIMALE || toleranceMetres > TOLERANCE_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.tolerance-geolocalisation-comprise-entre-m",
                    "La tolérance de géolocalisation est comprise entre {{toleranceMinimale}} et {{toleranceMaximale}} m.",
                    ParametreDeRefus.texte("toleranceMinimale", String.valueOf(TOLERANCE_MINIMALE)),
                    ParametreDeRefus.texte("toleranceMaximale", String.valueOf(TOLERANCE_MAXIMALE)));
        }
        if (arrondiMetres < ARRONDI_MINIMAL || arrondiMetres > ARRONDI_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.arrondi-distance-compris-entre-m",
                    "L'arrondi de la distance est compris entre {{arrondiMinimal}} et {{arrondiMaximal}} m.",
                    ParametreDeRefus.texte("arrondiMinimal", String.valueOf(ARRONDI_MINIMAL)),
                    ParametreDeRefus.texte("arrondiMaximal", String.valueOf(ARRONDI_MAXIMAL)));
        }
    }

    public static ReglesDePosition parDefaut() {
        return new ReglesDePosition(TOLERANCE_PAR_DEFAUT, ARRONDI_PAR_DEFAUT);
    }

    int arrondir(double distance) {
        return (int) Math.round(distance / arrondiMetres) * arrondiMetres;
    }

    boolean estArrondie(int distance) {
        return distance >= 0 && distance % arrondiMetres == 0;
    }
}
