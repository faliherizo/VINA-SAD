package ca.vinaitsolution.telesoin.domain.suivi;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;

/** Changement d'état d'un épisode de suivi : état, horodatage, auteur et motif documenté. */
public record TransitionSuivi(EtatSuivi etat, Instant survenueA, String auteur, String note) {

    public TransitionSuivi {
        if (etat == null || survenueA == null) {
            throw new RegleMetierViolee("refus.domaine.suivi.transition-suivi-porte-toujours-etat-horodatage",
                    "Une transition de suivi porte toujours un état et un horodatage.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.suivi.transition-suivi-porte-toujours-son-auteur",
                    "Une transition de suivi porte toujours son auteur.");
        }
    }

    public Optional<String> noteEventuelle() {
        return Optional.ofNullable(note).filter(texte -> !texte.isBlank());
    }
}
