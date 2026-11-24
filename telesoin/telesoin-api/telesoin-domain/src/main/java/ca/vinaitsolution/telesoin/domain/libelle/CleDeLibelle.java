package ca.vinaitsolution.telesoin.domain.libelle;

import java.util.regex.Pattern;

/**
 * Clé de traduction d'un libellé de l'interface, telle que le fichier de référence la déclare
 * ({@code navigation.administration.referentiels.libelle}) — critère 1.2, ADR-0087.
 *
 * <p>Objet valeur : la forme est vérifiée ici, l'existence par le {@link CatalogueDesLibelles}.
 */
public record CleDeLibelle(String valeur) implements Comparable<CleDeLibelle> {

    /** Assez pour les chemins les plus longs du plan de navigation, sans plus. */
    public static final int LONGUEUR_MAXIMALE = 160;

    private static final Pattern FORME = Pattern.compile("[a-z][a-z0-9-]*(\\.[a-z0-9][a-z0-9-]*)+");

    public CleDeLibelle {
        if (valeur == null || valeur.length() > LONGUEUR_MAXIMALE || !FORME.matcher(valeur).matches()) {
            throw new LibelleInvalide("« %s » n'est pas une clé de libellé : des mots en minuscules séparés par "
                    .formatted(valeur) + "des points, %d caractères au plus.".formatted(LONGUEUR_MAXIMALE));
        }
    }

    @Override
    public int compareTo(CleDeLibelle autre) {
        return valeur.compareTo(autre.valeur);
    }

    @Override
    public String toString() {
        return valeur;
    }
}
