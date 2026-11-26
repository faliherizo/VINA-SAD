package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

/**
 * Les règles d'un établissement pour le suivi des services rendus (critères 7.3, 7.4 et 7.6, ADR-0043),
 * lues dans les paramètres du module : les mécanismes de confirmation offerts, les natures qui exigent une
 * justification, la tolérance d'écart entre la durée rendue et la durée planifiée, et les règles de la
 * géolocalisation (ADR-0103).
 */
public record ReglesDesServicesRendus(Set<ModeDeConfirmation> modesOfferts, RegleDeJustification justification,
                                      Duration tolerance, ReglesDePosition position) {

    /** Tolérance d'écart de durée par défaut, en minutes : un paramètre de l'établissement, à valider. */
    public static final int TOLERANCE_PAR_DEFAUT = 15;

    public ReglesDesServicesRendus {
        modesOfferts = modesOfferts == null || modesOfferts.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(modesOfferts));
        justification = justification == null ? RegleDeJustification.parDefaut() : justification;
        tolerance = tolerance == null || tolerance.isNegative() ? Duration.ofMinutes(TOLERANCE_PAR_DEFAUT) : tolerance;
        position = position == null ? ReglesDePosition.parDefaut() : position;
    }

    /** Des règles de géolocalisation par défaut. */
    public ReglesDesServicesRendus(Set<ModeDeConfirmation> modesOfferts, RegleDeJustification justification,
                                   Duration tolerance) {
        this(modesOfferts, justification, tolerance, ReglesDePosition.parDefaut());
    }

    /** Les mécanismes déjà en service avant l'ADR-0103; ceux qui produisent une preuve attendent d'être activés. */
    public static ReglesDesServicesRendus parDefaut() {
        Set<ModeDeConfirmation> offerts = EnumSet.noneOf(ModeDeConfirmation.class);
        Arrays.stream(ModeDeConfirmation.values()).filter(ModeDeConfirmation::offertParDefaut).forEach(offerts::add);
        return new ReglesDesServicesRendus(offerts, RegleDeJustification.parDefaut(),
                Duration.ofMinutes(TOLERANCE_PAR_DEFAUT));
    }

    public boolean offre(ModeDeConfirmation mode) {
        return modesOfferts.contains(mode);
    }

    /** Refuse un mécanisme que l'établissement n'offre pas. */
    public void exigerOffert(ModeDeConfirmation mode) {
        if (mode == null || !offre(mode)) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.mecanisme-confirmation-offert-votre",
                    "Ce mécanisme de confirmation n'est pas offert dans votre établissement.");
        }
    }
}
