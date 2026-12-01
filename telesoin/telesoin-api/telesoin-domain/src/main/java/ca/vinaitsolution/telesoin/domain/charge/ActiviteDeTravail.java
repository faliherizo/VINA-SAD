package ca.vinaitsolution.telesoin.domain.charge;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Une occurrence d'intervention, vue par la charge de travail (critère 5.9 du Devis, ADR-0045) : ce que la
 * planification a prévu (ADR-0040) et, s'il a été confirmé, ce qui a été rendu (ADR-0043). Une copie, livrée
 * par le port {@link ActivitesDeTravail} — les charges ne lisent ni occurrence ni service rendu.
 *
 * @param mode      le mode d'intervention (référentiel « mode-d-intervention ») : le type d'activité du critère
 * @param prevue    la durée prévue de l'occurrence
 * @param annulee   vrai si l'occurrence a été annulée à la planification
 * @param realisee  la durée effective du service rendu en vigueur, si le service a eu lieu en tout ou en partie
 */
public record ActiviteDeTravail(UUID occurrence, IdentifiantEquipe equipe, Optional<IdentifiantUsager> usager,
                                IdentifiantValeur mode, LocalDate jour, Duration prevue, boolean annulee,
                                Set<String> intervenants, Optional<Duration> realisee) {

    public ActiviteDeTravail {
        if (occurrence == null || equipe == null || mode == null || jour == null || prevue == null) {
            throw new RegleMetierViolee("refus.domaine.charge.activite-porte-occurrence-equipe-mode-jour-duree",
                    "Une activité porte son occurrence, son équipe, son mode, son jour et sa "
                    + "durée prévue.");
        }
        usager = usager == null ? Optional.empty() : usager;
        intervenants = intervenants == null ? Set.of() : Set.copyOf(intervenants);
        realisee = realisee == null ? Optional.empty() : realisee;
    }

    /** Minutes prévues qui comptent encore : aucune pour une occurrence annulée. */
    public long minutesPlanifiees() {
        return annulee ? 0 : prevue.toMinutes();
    }

    public long minutesRealisees() {
        return realisee.map(Duration::toMinutes).orElse(0L);
    }

    /** Une occurrence annulée et jamais rendue ne compte nulle part. */
    public boolean compte() {
        return !annulee || realisee.isPresent();
    }

    public boolean estAssignee() {
        return !intervenants.isEmpty();
    }
}
