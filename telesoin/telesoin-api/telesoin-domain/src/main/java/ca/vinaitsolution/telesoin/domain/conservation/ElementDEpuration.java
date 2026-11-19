package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce qu'une épuration propose de détruire, et sur quel fondement.
 *
 * <p>Le dossier d'un usager nomme l'usager et le jour où il est devenu échu. Le journal n'en nomme
 * aucun : son échéance est le seuil — les entrées antérieures à ce jour s'épurent — et son volume le
 * nombre d'entrées visées.
 *
 * @param fondement les règles du calendrier appliquées, version comprise, telles qu'au rapport
 */
public record ElementDEpuration(ObjetConserve objet, Optional<UUID> usager, LocalDate echeance, long volume,
                                String fondement) {

    public ElementDEpuration {
        if (objet == null || usager == null || echeance == null || fondement == null || fondement.isBlank()) {
            throw new RegleMetierViolee("Un élément d'épuration dit ce qu'il vise, son échéance et son fondement.");
        }
        if ((objet == ObjetConserve.DOSSIER_DE_L_USAGER) != usager.isPresent()) {
            throw new RegleMetierViolee("Le dossier d'un usager nomme son usager; le journal n'en nomme aucun.");
        }
        if (volume < 0) {
            throw new RegleMetierViolee("Le volume d'un élément d'épuration n'est jamais négatif.");
        }
    }

    public static ElementDEpuration dossier(UUID usager, LocalDate echeance, String fondement) {
        return new ElementDEpuration(ObjetConserve.DOSSIER_DE_L_USAGER, Optional.of(usager), echeance, 1, fondement);
    }

    public static ElementDEpuration journal(LocalDate seuil, long entrees, String fondement) {
        return new ElementDEpuration(ObjetConserve.JOURNAL_D_UTILISATION, Optional.empty(), seuil, entrees, fondement);
    }
}
