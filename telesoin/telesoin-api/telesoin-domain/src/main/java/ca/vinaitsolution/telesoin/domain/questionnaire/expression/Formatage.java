package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.stream.Collectors;

/**
 * Écriture d'une valeur calculée telle qu'elle est conservée dans une fiche.
 *
 * <p>Même algorithme que l'évaluateur du navigateur, pas à pas : arrondi au millionième par
 * {@code Math.round}, puis écriture la plus courte qui relise le même nombre. Java et JavaScript
 * s'accordent sur ces deux opérations; ils divergent sur presque toutes les autres (« 1.0 » contre
 * « 1 », notation scientifique), d'où cette écriture explicite.
 */
public final class Formatage {

    private static final double MILLIONIEME = 1e6;
    private static final double SANS_ARRONDI = 1e9;

    private Formatage() {
    }

    /** Nombre arrondi au millionième, sans zéro superflu ni notation scientifique. */
    public static String nombre(double valeur) {
        // Au-delà du milliard, multiplier par un million dépasserait la précision d'un double : le
        // nombre est écrit tel quel, comme le fait l'évaluateur du navigateur.
        double arrondi = Math.abs(valeur) < SANS_ARRONDI ? Math.round(valeur * MILLIONIEME) / MILLIONIEME : valeur;
        if (arrondi == Math.rint(arrondi)) {
            return Long.toString((long) arrondi);
        }
        return BigDecimal.valueOf(arrondi).stripTrailingZeros().toPlainString();
    }

    /**
     * Valeur écrite dans la fiche : un booléen devient « OUI » ou « NON », comme une réponse de type
     * oui/non, et l'inconnu devient une chaîne vide — la fiche n'en retient rien.
     */
    public static String pourLaFiche(Valeur valeur) {
        return switch (valeur) {
            case Valeur.Nombre nombre -> nombre(nombre.valeur());
            case Valeur.Texte texte -> texte.valeur();
            case Valeur.Booleen booleen -> booleen.valeur() ? "OUI" : "NON";
            case Valeur.Jour jour -> LocalDate.ofEpochDay(jour.jourEpoque()).toString();
            case Valeur.Liste liste -> liste.elements().stream().map(Formatage::pourLaFiche)
                    .filter(element -> !element.isEmpty()).collect(Collectors.joining(","));
            case Valeur.Nulle nulle -> "";
        };
    }
}
