package ca.vinaitsolution.telesoin.domain.charge;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/** Qui a fait le geste, et quand : l'attribution comme sa fin restent signées. */
public record Trace(String par, Instant le) {

    public Trace {
        if (par == null || par.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.charge.geste-charge-cas-porte-auteur-instant",
                    "Un geste sur la charge de cas porte son auteur et son instant.");
        }
    }
}
