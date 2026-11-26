package ca.vinaitsolution.telesoin.domain.alerte;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;

/**
 * Changement d'état d'une alerte : quel état, quand, par qui, avec quelle note.
 *
 * <p>Fait en écriture seule. La séquence complète des transitions constitue la traçabilité exigée à
 * la section 17.1 de l'avis ; aucune n'est jamais supprimée ni modifiée.
 */
public record TransitionAlerte(EtatAlerte etat, Instant survenueA, String auteur, String note) {

    public TransitionAlerte {
        if (etat == null || survenueA == null) {
            throw new RegleMetierViolee("refus.domaine.alerte.transition-alerte-porte-toujours-etat-horodatage",
                    "Une transition d'alerte porte toujours un état et un horodatage.");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.alerte.transition-alerte-porte-toujours-son-auteur",
                    "Une transition d'alerte porte toujours son auteur.");
        }
    }

    public Optional<String> noteEventuelle() {
        return Optional.ofNullable(note).filter(texte -> !texte.isBlank());
    }
}
