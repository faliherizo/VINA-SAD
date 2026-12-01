package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Durée d'une règle du calendrier : un nombre de mois, une conservation permanente, ou rien encore —
 * « à fixer par l'établissement ».
 *
 * <p>La plateforme n'invente aucune durée légale : seule une durée en mois fait échoir quelque chose.
 * À fixer ou permanente, la règle ne détruit rien.
 *
 * @param mois nombre de mois, de 1 à {@value #MOIS_MAXIMUM}, ou {@code null}
 */
public record DureeDeConservation(Integer mois, boolean permanente) {

    public static final int MOIS_MAXIMUM = 1200;

    public DureeDeConservation {
        if (mois != null && permanente) {
            throw new RegleMetierViolee("refus.domaine.conservation.conservation-permanente-duree-mois",
                    "Une conservation permanente n'a pas de durée en mois.");
        }
        if (mois != null && (mois < 1 || mois > MOIS_MAXIMUM)) {
            throw new RegleMetierViolee("refus.domaine.conservation.duree-conservation-compte-1-mois",
                    "Une durée de conservation compte de 1 à {{moisMaximum}} mois.",
                    ParametreDeRefus.texte("moisMaximum", String.valueOf(MOIS_MAXIMUM)));
        }
    }

    public static DureeDeConservation aFixer() {
        return new DureeDeConservation(null, false);
    }

    public static DureeDeConservation enMois(int mois) {
        return new DureeDeConservation(mois, false);
    }

    public static DureeDeConservation conservationPermanente() {
        return new DureeDeConservation(null, true);
    }

    /** Vrai si la durée fait échoir quelque chose : un nombre de mois est fixé. */
    public boolean estEnMois() {
        return mois != null;
    }

    /** Le jour de l'échéance, s'il en est une : à fixer ou permanente, rien n'échoit. */
    public Optional<LocalDate> echeance(LocalDate depart) {
        return estEnMois() ? Optional.of(depart.plusMonths(mois)) : Optional.empty();
    }

    public String enClair() {
        if (permanente) {
            return "Conservation permanente";
        }
        return estEnMois() ? mois + " mois" : "À fixer par l'établissement";
    }
}
