package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;

/**
 * Le motif d'un geste de continuité (critères 2.7, 5.5, 5.11 et 5.12 du Devis, ADR-0044) : une valeur du
 * référentiel de l'établissement — motif de transfert ou de suspension — et, au besoin, une précision en
 * clair. Le code ne lit jamais la valeur : il la consigne, l'écran la nomme.
 */
public record MotifDeChangement(IdentifiantValeur motif, Optional<String> precision) {

    static final int PRECISION_MAXIMALE = 512;

    public MotifDeChangement {
        if (motif == null) {
            throw new RegleMetierViolee("refus.domaine.planification.transfert-reassignation-suspension-dit-pourquoi",
                    "Un transfert, une réassignation ou une suspension dit pourquoi : choisissez "
                    + "un motif.");
        }
        precision = precision == null ? Optional.empty()
                : precision.map(String::strip).filter(texte -> !texte.isEmpty());
        if (precision.map(String::length).orElse(0) > PRECISION_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.planification.precision-motif-tient-caracteres",
                    "La précision du motif tient en {{precisionMaximale}} caractères.",
                    ParametreDeRefus.texte("precisionMaximale", String.valueOf(PRECISION_MAXIMALE)));
        }
    }

    public static MotifDeChangement de(IdentifiantValeur motif, String precision) {
        return new MotifDeChangement(motif, Optional.ofNullable(precision));
    }
}
