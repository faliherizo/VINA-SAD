package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/** Qui pose un geste de facturation, et quand (US-630, ADR-0250). */
public record Geste(String par, Instant le) {

    public Geste {
        if (par == null || par.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.geste-signe",
                    "Un geste de facturation porte son auteur et son instant.");
        }
    }
}
