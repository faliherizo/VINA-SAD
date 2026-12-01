package ca.vinaitsolution.telesoin.domain.continuite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/** Qui a fait un geste de continuité, et quand (ADR-0044) : la base de toute trace en ajout seul. */
public record Geste(String par, Instant le) {

    public Geste {
        if (par == null || par.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.continuite.geste-continuite-nomme-auteur-date",
                    "Un geste de continuité nomme son auteur et sa date.");
        }
    }
}
