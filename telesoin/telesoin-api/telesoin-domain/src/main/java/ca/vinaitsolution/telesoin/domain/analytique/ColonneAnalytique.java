package ca.vinaitsolution.telesoin.domain.analytique;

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
            throw new RequeteAnalytiqueInvalide("Nom de colonne analytique invalide : « %s ».".formatted(nom));
        }
        if (nature == null) {
            throw new RequeteAnalytiqueInvalide("La colonne « %s » déclare sa nature.".formatted(nom));
        }
        if (description == null || description.isBlank()) {
            throw new RequeteAnalytiqueInvalide(
                    "La colonne « %s » n'est pas documentée au dictionnaire de données.".formatted(nom));
        }
        description = description.strip();
    }
}
