package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un changement du format en vigueur (critère 9.1, ADR-0110), pour un prestataire ou pour tous : une version activée,
 * ou — sans version — le retour au format hérité (celui de l'établissement, sinon TFP1). Motivé, en ajout seul.
 */
public record MiseEnVigueurDeFormat(UUID identifiant, Optional<UUID> prestataire, Optional<UUID> format, String motif,
                                    String par, Instant le) {

    public static final int MOTIF_MAXIMUM = 300;

    public MiseEnVigueurDeFormat {
        if (identifiant == null || prestataire == null || format == null || par == null || par.isBlank()
                || le == null) {
            throw new RegleMetierViolee("refus.domaine.facturation.changement-format-auteur-instant",
                    "Un changement de format a un auteur et un instant.");
        }
        motif = TexteDeFormat.exiger(motif, MOTIF_MAXIMUM, "Le motif du changement de format");
    }
}
