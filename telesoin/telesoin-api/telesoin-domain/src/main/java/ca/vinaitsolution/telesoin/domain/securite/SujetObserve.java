package ca.vinaitsolution.telesoin.domain.securite;

import java.util.Comparator;

/**
 * Ce sur quoi porte une règle : l'auteur des refus, le compte verrouillé, le numéro de série de
 * l'appareil. Deux constats du même sujet, par la même règle, se suivent sans se recouvrir.
 */
public record SujetObserve(RegleDeDetection regle, String sujet) implements Comparable<SujetObserve> {

    private static final Comparator<SujetObserve> ORDRE =
            Comparator.comparing(SujetObserve::regle).thenComparing(SujetObserve::sujet);

    public SujetObserve {
        if (regle == null || sujet == null || sujet.isBlank()) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.sujet-observe-porte-regle-designation",
                    "Un sujet observé porte sa règle et sa désignation.");
        }
    }

    @Override
    public int compareTo(SujetObserve autre) {
        return ORDRE.compare(this, autre);
    }
}
