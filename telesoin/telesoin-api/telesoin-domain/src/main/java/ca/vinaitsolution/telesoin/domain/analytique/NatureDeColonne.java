package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;

/**
 * Ce qu'une colonne d'une vue analytique contient, déduit de son type en base (critère 11.3, ADR-0098).
 *
 * <p>Fermée et codée : chaque nature dit quelles comparaisons un filtre peut lui appliquer et quelle valeur il
 * attend, et l'adaptateur de lecture traduit chacune en un prédicat paramétré. Une nature ajoutée sans son
 * prédicat ne filtrerait rien.
 */
public enum NatureDeColonne {

    /** Texte, code ou identifiant technique : « contient » (sans égard à la casse) et « égal ». */
    TEXTE(EnumSet.of(OperateurDeFiltre.CONTIENT, OperateurDeFiltre.EGAL)),
    /** Nombre entier ou décimal. */
    NOMBRE(EnumSet.of(OperateurDeFiltre.EGAL, OperateurDeFiltre.AU_MOINS, OperateurDeFiltre.AU_PLUS)),
    /** Jour civil. Un filtre compare des jours. */
    DATE(EnumSet.of(OperateurDeFiltre.EGAL, OperateurDeFiltre.AU_MOINS, OperateurDeFiltre.AU_PLUS)),
    /** Instant (UTC). Un filtre compare le jour de l'instant : « égal » retient la journée entière. */
    INSTANT(EnumSet.of(OperateurDeFiltre.EGAL, OperateurDeFiltre.AU_MOINS, OperateurDeFiltre.AU_PLUS)),
    /** Vrai ou faux. */
    BOOLEEN(EnumSet.of(OperateurDeFiltre.EGAL));

    private final Set<OperateurDeFiltre> comparaisons;

    NatureDeColonne(Set<OperateurDeFiltre> comparaisons) {
        this.comparaisons = comparaisons;
    }

    public Set<OperateurDeFiltre> comparaisons() {
        return EnumSet.copyOf(comparaisons);
    }

    public boolean admet(OperateurDeFiltre operateur) {
        return comparaisons.contains(operateur);
    }

    /** La valeur saisie, interprétée selon cette nature, ou un refus qui dit quoi saisir. */
    public ValeurDeFiltre interpreter(String colonne, String saisie) {
        String valeur = saisie.strip();
        return switch (this) {
            case TEXTE -> new ValeurDeFiltre.Texte(valeur);
            case NOMBRE -> new ValeurDeFiltre.Nombre(nombre(colonne, valeur));
            case DATE, INSTANT -> new ValeurDeFiltre.Jour(jour(colonne, valeur));
            case BOOLEEN -> new ValeurDeFiltre.Booleen(booleen(colonne, valeur));
        };
    }

    private static BigDecimal nombre(String colonne, String valeur) {
        try {
            return new BigDecimal(valeur.replace(',', '.'));
        } catch (NumberFormatException pasUnNombre) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.colonne-numerique-nombre",
                    "La colonne « {{colonne}} » est numérique : « {{valeur}} » n'est pas un nombre.",
                    ParametreDeRefus.texte("colonne", String.valueOf(colonne)),
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        }
    }

    private static LocalDate jour(String colonne, String valeur) {
        try {
            return LocalDate.parse(valeur);
        } catch (DateTimeParseException pasUnJour) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.colonne-datee-saisissez-jour-aaaa-mm-jj",
                    "La colonne « {{colonne}} » est datée : saisissez un jour AAAA-MM-JJ, non « {{valeur}} ».",
                    ParametreDeRefus.texte("colonne", String.valueOf(colonne)),
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        }
    }

    private static boolean booleen(String colonne, String valeur) {
        return switch (valeur.toLowerCase(Locale.CANADA_FRENCH)) {
            case "vrai", "oui", "true" -> true;
            case "faux", "non", "false" -> false;
            default -> throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.colonne-vaut-vrai-faux-non",
                    "La colonne « {{colonne}} » vaut « vrai » ou « faux », non « {{valeur}} ».",
                    ParametreDeRefus.texte("colonne", String.valueOf(colonne)),
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        };
    }
}
