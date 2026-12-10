package ca.vinaitsolution.telesoin.domain.securite;

import java.time.Instant;

/** Une trace relevée par une règle : un refus, un verrouillage, une trame — à tel instant. */
public record Occurrence(SujetObserve sujet, Instant a) {

    public Occurrence {
        if (sujet == null || a == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.occurrence-porte-sujet-instant",
                    "Une occurrence porte son sujet et son instant.");
        }
    }
}
