package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.ArrayList;
import java.util.List;

/**
 * Polyligne encodée, précision 5 (critères 6.3, 6.4; ADR-0104) : le format que rend le moteur d'itinéraires et que
 * lisent les cartes, web et mobile. Une suite de points tient en quelques centaines de caractères imprimables, ce
 * qui la range en une colonne de texte et la fait voyager dans le paquet de tournée sans le gonfler.
 */
public final class Polyligne {

    private static final double FACTEUR = 1e5;
    private static final int DECALAGE = 63;
    private static final int SUITE = 0x20;
    private static final int CINQ_BITS = 0x1f;

    private Polyligne() {
    }

    /** Les points, encodés dans l'ordre. */
    public static String encoder(List<Coordonnees> points) {
        StringBuilder texte = new StringBuilder();
        long latitude = 0;
        long longitude = 0;
        for (Coordonnees point : points) {
            long lat = Math.round(point.latitude() * FACTEUR);
            long lon = Math.round(point.longitude() * FACTEUR);
            ecrire(texte, lat - latitude);
            ecrire(texte, lon - longitude);
            latitude = lat;
            longitude = lon;
        }
        return texte.toString();
    }

    /** Les points d'une polyligne; une polyligne tronquée ou hors de l'alphabet est refusée. */
    public static List<Coordonnees> decoder(String polyligne) {
        if (polyligne == null) {
            throw new RegleMetierViolee("refus.domaine.route.polyligne-texte", "Une polyligne est un texte.");
        }
        List<Coordonnees> points = new ArrayList<>();
        int[] curseur = {0};
        long latitude = 0;
        long longitude = 0;
        while (curseur[0] < polyligne.length()) {
            latitude += lire(polyligne, curseur);
            longitude += lire(polyligne, curseur);
            points.add(new Coordonnees(latitude / FACTEUR, longitude / FACTEUR));
        }
        return points;
    }

    private static void ecrire(StringBuilder texte, long ecart) {
        long valeur = ecart < 0 ? ~(ecart << 1) : ecart << 1;
        while (valeur >= SUITE) {
            texte.append((char) ((SUITE | (valeur & CINQ_BITS)) + DECALAGE));
            valeur >>= 5;
        }
        texte.append((char) (valeur + DECALAGE));
    }

    private static long lire(String polyligne, int[] curseur) {
        long resultat = 0;
        int rang = 0;
        int morceau;
        do {
            if (curseur[0] >= polyligne.length()) {
                throw new RegleMetierViolee("refus.domaine.route.polyligne-tronquee", "La polyligne est tronquée.");
            }
            morceau = polyligne.charAt(curseur[0]++) - DECALAGE;
            if (morceau < 0 || morceau > DECALAGE) {
                throw new RegleMetierViolee("refus.domaine.route.polyligne-contient-caractere-hors-alphabet",
                        "La polyligne contient un caractère hors de son alphabet.");
            }
            resultat |= (long) (morceau & CINQ_BITS) << rang;
            rang += 5;
        } while (morceau >= SUITE);
        return (resultat & 1) != 0 ? ~(resultat >> 1) : resultat >> 1;
    }
}
