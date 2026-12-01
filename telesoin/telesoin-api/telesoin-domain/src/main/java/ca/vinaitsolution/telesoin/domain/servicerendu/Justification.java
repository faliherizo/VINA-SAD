package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;

/**
 * Pourquoi un service n'a pas été entièrement réalisé (critère 7.3, ADR-0043) : un motif du référentiel
 * et, si ce motif l'exige — « Autre motif » —, une précision en clair.
 */
public record Justification(IdentifiantValeur motif, Optional<String> precision) {

    static final int PRECISION_MAXIMALE = 500;

    public Justification {
        if (motif == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.justification-nomme-son-motif",
                    "Une justification nomme son motif.");
        }
        precision = precision == null ? Optional.empty()
                : precision.map(String::strip).filter(texte -> !texte.isEmpty());
        if (precision.map(String::length).orElse(0) > PRECISION_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.precision-tient-caracteres",
                    "La précision tient en {{precisionMaximale}} caractères.",
                    ParametreDeRefus.texte("precisionMaximale", String.valueOf(PRECISION_MAXIMALE)));
        }
    }

    /** La justification d'après ce motif : s'il exige une précision et qu'elle manque, elle est refusée. */
    public static Justification selon(IdentifiantValeur motif, boolean precisionExigee, String precision) {
        Justification justification = new Justification(motif, Optional.ofNullable(precision));
        if (precisionExigee && justification.precision().isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.motif-demande-precision-expliquez-passe",
                    "Ce motif demande une précision : expliquez ce qui s'est passé.");
        }
        return justification;
    }
}
