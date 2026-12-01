package ca.vinaitsolution.telesoin.domain.usager;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Le découpage d'une ligne d'un fichier du RSIPA en cellules, entre guillemets ou non (RFC 4180, sans cellule sur
 * plusieurs lignes), en une seule passe linéaire (ADR-0177) : aucun motif n'est évalué.
 */
final class DecoupageRsipa {

    static final int CELLULES_MAXIMUM = 200;
    private static final char GUILLEMET = '"';

    private final char separateur;
    private final List<String> cellules = new ArrayList<>();
    private final StringBuilder cellule = new StringBuilder();
    private boolean ouverte;
    private boolean guillemetEnAttente;

    private DecoupageRsipa(char separateur) {
        this.separateur = separateur;
    }

    /** Les cellules de la ligne; vide si un guillemet reste ouvert ou si elle en porte plus de deux cents. */
    static Optional<List<String>> decouper(String ligne, char separateur) {
        DecoupageRsipa decoupage = new DecoupageRsipa(separateur);
        ligne.chars().forEach(signe -> decoupage.lire((char) signe));
        return decoupage.finir();
    }

    private void lire(char signe) {
        if (signe == GUILLEMET) {
            // Un guillemet doublé dans une cellule encadrée s'écrit : le second rouvre la cellule.
            if (guillemetEnAttente) {
                cellule.append(GUILLEMET);
            }
            guillemetEnAttente = ouverte;
            ouverte = !ouverte;
            return;
        }
        guillemetEnAttente = false;
        if (signe == separateur && !ouverte) {
            clore();
        } else {
            cellule.append(signe);
        }
    }

    private void clore() {
        cellules.add(cellule.toString());
        cellule.setLength(0);
    }

    private Optional<List<String>> finir() {
        clore();
        return ouverte || cellules.size() > CELLULES_MAXIMUM ? Optional.empty() : Optional.of(List.copyOf(cellules));
    }
}
