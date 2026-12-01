package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.ArrayList;
import java.util.List;

/** Le découpage d'une ligne en champs, entre guillemets ou non (critère 9.1, ADR-0110), en une seule passe. */
final class DecoupageDeLigne {

    private static final int CHAMPS_MAXIMUM = 200;
    private static final char GUILLEMET = '"';

    private final char separateur;
    private final boolean guillemets;
    private final List<String> champs = new ArrayList<>();
    private final StringBuilder champ = new StringBuilder();
    private boolean ouvert;

    private DecoupageDeLigne(char separateur, boolean guillemets) {
        this.separateur = separateur;
        this.guillemets = guillemets;
    }

    static List<String> decouper(String ligne, char separateur, boolean guillemets) {
        DecoupageDeLigne decoupage = new DecoupageDeLigne(separateur, guillemets);
        char precedent = separateur;
        for (char signe : ligne.toCharArray()) {
            decoupage.lire(signe, precedent);
            precedent = signe;
        }
        return decoupage.finir();
    }

    private void lire(char signe, char precedent) {
        if (guillemets && signe == GUILLEMET) {
            // Un guillemet doublé, dans un champ : le second rouvre le champ et s'écrit.
            if (!ouvert && precedent == GUILLEMET) {
                champ.append(signe);
            }
            ouvert = !ouvert;
        } else if (signe == separateur && !ouvert) {
            clore();
        } else {
            champ.append(signe);
        }
    }

    private void clore() {
        champs.add(champ.toString());
        champ.setLength(0);
    }

    private List<String> finir() {
        clore();
        if (ouvert) {
            throw new RegleMetierViolee("refus.domaine.facturation.guillemet-ouvert-referme",
                    "un guillemet ouvert n'est pas refermé.");
        }
        if (champs.size() > CHAMPS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.facturation.ligne-porte-plus-champs",
                    "la ligne porte plus de {{champsMaximum}} champs.",
                    ParametreDeRefus.texte("champsMaximum", String.valueOf(CHAMPS_MAXIMUM)));
        }
        return champs;
    }
}
