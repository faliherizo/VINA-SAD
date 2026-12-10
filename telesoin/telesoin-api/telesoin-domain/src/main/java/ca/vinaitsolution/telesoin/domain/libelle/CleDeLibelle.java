package ca.vinaitsolution.telesoin.domain.libelle;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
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
            throw new LibelleInvalide("refus.domaine.libelle.cle-libelle-mots-minuscules-separes",
                    "« {{valeur}} » n'est pas une clé de libellé : des mots en minuscules séparés par des points, "
                    + "{{longueurMaximale}} caractères au plus.", ParametreDeRefus.texte("valeur", valeur),
                    ParametreDeRefus.nombre("longueurMaximale", LONGUEUR_MAXIMALE));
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
