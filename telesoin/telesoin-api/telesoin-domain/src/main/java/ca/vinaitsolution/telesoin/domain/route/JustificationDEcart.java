package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.UUID;

/**
 * Le motif d'un écart entre la route planifiée et la route exécutée (critère 6.6 du Devis, ADR-0070), pour une
 * visite : une valeur du référentiel « motif-d-ecart-de-route » et, au besoin, une précision. En ajout seul : une
 * nouvelle justification s'ajoute, la plus récente fait foi.
 *
 * @param precision la précision, en clair; {@code null} si aucune
 */
public record JustificationDEcart(UUID identifiant, IdentifiantEtablissement etablissement, UUID occurrence,
                                  IdentifiantValeur motif, String precision, String par, Instant le) {

    static final int PRECISION_MAXIMALE = 600;

    public JustificationDEcart {
        if (identifiant == null || etablissement == null || occurrence == null || motif == null || le == null) {
            throw new RegleMetierViolee("refus.domaine.route.justification-ecart-nomme-visite-motif-date",
                    "Une justification d'écart nomme sa visite, son motif et sa date.");
        }
        if (par == null || par.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.route.justification-ecart-nomme-auteur",
                    "Une justification d'écart nomme son auteur.");
        }
        precision = precision == null || precision.isBlank() ? null : precision.strip();
        if (precision != null && precision.length() > PRECISION_MAXIMALE) {
            throw new RegleMetierViolee("refus.domaine.route.precision-tient-caracteres",
                    "La précision tient en {{precisionMaximale}} caractères.",
                    ParametreDeRefus.texte("precisionMaximale", String.valueOf(PRECISION_MAXIMALE)));
        }
    }
}
