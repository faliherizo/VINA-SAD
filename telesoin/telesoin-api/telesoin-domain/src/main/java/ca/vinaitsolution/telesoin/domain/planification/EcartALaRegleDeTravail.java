package ca.vinaitsolution.telesoin.domain.planification;

import java.time.Duration;
import java.time.LocalDate;

/**
 * Ce qu'une règle de travail constate (US-583) : la règle, sa limite, ce qui est prévu, et le jour en cause — le jour
 * visé pour une journée ou un repos, le lundi pour une semaine.
 *
 * @param constate pour un repos, la durée du repos laissé; pour un maximum, les heures prévues
 */
public record EcartALaRegleDeTravail(RegleDeTravail regle, Duration limite, Duration constate, LocalDate jour) {

    /** De combien la règle est franchie : le repos qui manque, ou les heures en trop. */
    public Duration ecart() {
        return regle == RegleDeTravail.REPOS_MINIMAL ? limite.minus(constate) : constate.minus(limite);
    }
}
