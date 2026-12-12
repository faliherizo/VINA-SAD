package ca.vinaitsolution.telesoin.domain.planification;

import java.util.List;

/**
 * Une page de rendez-vous lue par le relevé des horaires, et le nombre total de rendez-vous de la fenêtre (critère
 * 17.6; ADR-0231).
 */
public record TrancheDeRendezVous(List<RendezVousPlanifie> rendezVous, long total) {

    public TrancheDeRendezVous {
        rendezVous = rendezVous == null ? List.of() : List.copyOf(rendezVous);
        total = Math.max(total, rendezVous.size());
    }
}
