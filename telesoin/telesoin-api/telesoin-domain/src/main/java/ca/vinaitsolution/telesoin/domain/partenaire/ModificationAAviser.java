package ca.vinaitsolution.telesoin.domain.partenaire;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Un geste de l'établissement sur ce qui est confié à un partenaire, dont son portail l'avise (critère 8.6, US-617,
 * ADR-0218) : la priorité ou l'échéance d'une demande confiée, une pièce partagée ou retirée, une décision sur un
 * dépôt ou un service déclaré, un plan partagé modifié. Le fait est relu du module qui le garde, en ajout seul; il
 * nomme le partenaire qu'il concerne, pour que le fil d'un autre partenaire le refuse.
 *
 * @param partenaire le partenaire que le geste concerne — celui du mandat ou de l'accès au plan
 * @param reference  ce que l'avis désigne au portail : le mandat, ou l'accès au plan
 * @param le         l'instant du geste
 */
public record ModificationAAviser(NatureDAvis nature, UUID partenaire, UUID reference, Instant le) {

    public ModificationAAviser {
        Objects.requireNonNull(nature, "nature");
        Objects.requireNonNull(partenaire, "partenaire");
        Objects.requireNonNull(reference, "reference");
        Objects.requireNonNull(le, "le");
    }

    /** Vrai si le geste concerne ce partenaire. */
    public boolean concerne(UUID unPartenaire) {
        return partenaire.equals(unPartenaire);
    }
}
