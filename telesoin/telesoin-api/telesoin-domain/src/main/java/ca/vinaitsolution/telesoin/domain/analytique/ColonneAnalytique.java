package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.regex.Pattern;

/**
 * Une colonne d'une vue analytique, telle que le dictionnaire de données la décrit (critère 11.3, ADR-0098).
 *
 * <p>Son nom vient du catalogue de la base et non d'une saisie; il est néanmoins contraint à un identifiant
 * SQL simple, pour qu'aucun nom ne puisse porter autre chose qu'un nom. Sans description, la colonne n'est pas
 * documentée : elle n'entre pas au catalogue.
 */
public record ColonneAnalytique(String nom, NatureDeColonne nature, String description) {

    static final Pattern IDENTIFIANT = Pattern.compile("[a-z_][a-z0-9_]{0,62}");

    public ColonneAnalytique {
        if (nom == null || !IDENTIFIANT.matcher(nom).matches()) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.nom-colonne-analytique-invalide",
                    "Nom de colonne analytique invalide : « {{nom}} ».",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
        if (nature == null) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.colonne-declare-nature",
                    "La colonne « {{nom}} » déclare sa nature.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
        if (description == null || description.isBlank()) {
            throw new RequeteAnalytiqueInvalide("refus.domaine.analytique.colonne-documentee-dictionnaire-donnees",
                    "La colonne « {{nom}} » n'est pas documentée au dictionnaire de données.",
                    ParametreDeRefus.texte("nom", String.valueOf(nom)));
        }
        description = description.strip();
    }
}
