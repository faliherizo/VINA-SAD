package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;

/**
 * Les durées (secondes) et distances (mètres) de trajet entre chaque paire de points, dans l'ordre des points
 * (critère 6.1, ADR-0062). Une valeur absente — aucun chemin — vaut {@link #INACCESSIBLE}.
 */
public record MatriceDeDeplacements(long[][] durees, long[][] distances) {

    public static final long INACCESSIBLE = Long.MAX_VALUE;

    /** Port du moteur d'itinéraires : la matrice entre ces points, sur le réseau routier. */
    public interface Calcul {
        MatriceDeDeplacements entre(List<Coordonnees> points);
    }

    public MatriceDeDeplacements {
        if (durees == null || distances == null || durees.length != distances.length) {
            throw new RegleMetierViolee("refus.domaine.route.matrice-deplacements-porte-durees-distances-meme-taille",
                    "Une matrice de déplacements porte des durées et des distances de même taille.");
        }
        for (int ligne = 0; ligne < durees.length; ligne++) {
            if (durees[ligne].length != durees.length || distances[ligne].length != durees.length) {
                throw new RegleMetierViolee("refus.domaine.route.matrice-deplacements-carree",
                        "Une matrice de déplacements est carrée.");
            }
        }
    }

    public int taille() {
        return durees.length;
    }

    public long duree(int de, int vers) {
        return durees[de][vers];
    }

    public long distance(int de, int vers) {
        return distances[de][vers];
    }
}
