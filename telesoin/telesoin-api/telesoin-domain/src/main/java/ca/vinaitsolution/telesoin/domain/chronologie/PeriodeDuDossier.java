package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;

/**
 * Une période de lecture du dossier, ouverte d'un côté ou des deux (ADR-0042).
 *
 * <p>Le début est compris et la fin exclue : deux périodes qui se suivent ne comptent jamais deux fois
 * le même élément. Les jours civils de l'écran deviennent ces deux instants au fuseau de l'établissement,
 * dans la couche application; le domaine ne connaît pas de fuseau.
 *
 * @param depuis premier instant retenu
 * @param avant  premier instant exclu
 */
public record PeriodeDuDossier(Optional<Instant> depuis, Optional<Instant> avant) {

    public static final PeriodeDuDossier TOUTE = new PeriodeDuDossier(Optional.empty(), Optional.empty());

    public PeriodeDuDossier {
        depuis = depuis == null ? Optional.empty() : depuis;
        avant = avant == null ? Optional.empty() : avant;
        if (depuis.isPresent() && avant.isPresent() && !depuis.get().isBefore(avant.get())) {
            throw new RegleMetierViolee("refus.domaine.chronologie.periode-doit-commencer-avant-finir-date-debut",
                    "La période doit commencer avant de finir : la date de début est après la "
                    + "date de fin.");
        }
    }

    public boolean contient(Instant instant) {
        return depuis.map(debut -> !instant.isBefore(debut)).orElse(true)
                && avant.map(instant::isBefore).orElse(true);
    }
}
