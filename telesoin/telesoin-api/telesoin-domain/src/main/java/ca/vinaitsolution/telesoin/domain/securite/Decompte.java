package ca.vinaitsolution.telesoin.domain.securite;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;

/** Combien d'occurrences, de la première à la dernière : ce que la personne qui qualifie doit lire d'abord. */
public record Decompte(int nombre, Instant premiere, Instant derniere) {

    public Decompte {
        if (nombre < 1 || premiere == null || derniere == null || derniere.isBefore(premiere)) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.decompte-porte-moins-occurrence-premiere-derniere",
                    "Un décompte porte au moins une occurrence, de la première à la dernière.");
        }
    }

    static Decompte de(Collection<Instant> instants) {
        return new Decompte(instants.size(), instants.stream().min(Comparator.naturalOrder()).orElse(null),
                instants.stream().max(Comparator.naturalOrder()).orElse(null));
    }
}
