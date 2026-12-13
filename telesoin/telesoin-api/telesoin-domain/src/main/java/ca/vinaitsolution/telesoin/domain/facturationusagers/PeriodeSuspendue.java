package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;

/**
 * Une suspension d'un suivi, du jour où il a été suspendu au jour où il a été réactivé (US-630, ADR-0250). Ces deux
 * jours ont chacun une part de suivi actif; seuls les jours d'entre eux sont entièrement suspendus.
 *
 * @param fin jour de la réactivation, ou {@code null} si le suivi n'a pas été réactivé
 */
public record PeriodeSuspendue(LocalDate debut, LocalDate fin) {

    public PeriodeSuspendue {
        if (debut == null || fin != null && fin.isBefore(debut)) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.suspension-ordonnee",
                    "Une suspension porte son premier jour, et sa réactivation ne le précède pas.");
        }
    }

    /** Vrai si ce jour est suspendu du premier au dernier instant. */
    public boolean suspendTout(LocalDate jour) {
        return jour.isAfter(debut) && (fin == null || jour.isBefore(fin));
    }
}
