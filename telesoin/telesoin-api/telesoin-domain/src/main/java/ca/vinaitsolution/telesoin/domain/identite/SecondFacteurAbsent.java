package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Le compte n'a aucun second facteur inscrit (US-645) : il n'y a rien à réinitialiser. */
public class SecondFacteurAbsent extends RegleMetierViolee {

    public SecondFacteurAbsent() {
        super("refus.domaine.identite.second-facteur-absent", "Ce compte n'a aucun second facteur à réinitialiser.");
    }
}
