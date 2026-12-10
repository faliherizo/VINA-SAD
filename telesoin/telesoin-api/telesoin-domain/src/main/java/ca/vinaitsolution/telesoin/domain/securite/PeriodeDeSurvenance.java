package ca.vinaitsolution.telesoin.domain.securite;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Rubrique iii) du signalement (10.23.05 b) : la date ou la période de l'événement, ou une approximation.
 *
 * @param au            fin de la période, ou {@code null} pour une date unique
 * @param approximative la période est estimée, non établie — le contrat l'admet, à condition de le dire
 */
public record PeriodeDeSurvenance(LocalDate du, LocalDate au, boolean approximative) {

    public PeriodeDeSurvenance {
        if (du == null) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.rubrique-iii-date-debut-periode-besoin-approximatif",
                    "Rubrique iii) : la date ou le début de la période, au besoin approximatif.");
        }
        if (au != null && au.isBefore(du)) {
            throw new EvenementDeSecuriteInvalide("refus.domaine.securite.rubrique-iii-fin-periode-precede-debut",
                    "Rubrique iii) : la fin de la période précède son début.");
        }
    }

    public Optional<LocalDate> fin() {
        return Optional.ofNullable(au);
    }
}
