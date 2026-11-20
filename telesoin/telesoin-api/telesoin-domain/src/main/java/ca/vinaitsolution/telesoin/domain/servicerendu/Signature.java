package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;

/**
 * Qui affirme une version d'un service rendu, quand, par quel mécanisme (critère 7.6), et d'après quelle
 * pièce quand le mécanisme l'exige.
 */
public record Signature(String auteur, Instant le, ModeDeConfirmation mode, Optional<String> provenance) {

    static final int PROVENANCE_MAXIMALE = 500;

    public Signature {
        if (auteur == null || auteur.isBlank() || le == null) {
            throw new RegleMetierViolee("Une confirmation nomme son auteur et sa date.");
        }
        if (mode == null) {
            throw new RegleMetierViolee("Choisissez le mécanisme de confirmation.");
        }
        provenance = provenance == null ? Optional.empty()
                : provenance.map(String::strip).filter(texte -> !texte.isEmpty());
        if (mode.exigeUneProvenance() && provenance.isEmpty()) {
            throw new RegleMetierViolee("Une saisie a posteriori cite sa provenance : feuille de route, appel de "
                    + "l'intervenant…");
        }
        if (provenance.map(String::length).orElse(0) > PROVENANCE_MAXIMALE) {
            throw new RegleMetierViolee("La provenance tient en %d caractères.".formatted(PROVENANCE_MAXIMALE));
        }
    }
}
