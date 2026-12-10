package ca.vinaitsolution.telesoin.domain.plateforme;

import java.time.LocalDate;
import java.util.Optional;

/**
 * Période de validité d'une autorisation, du {@code du} au {@code au} <strong>inclus</strong>, ouverte
 * si {@code au} est absent.
 *
 * <p>Inclus, à la différence des activations de module : l'organisme écrit « valide jusqu'au
 * 31 décembre », et le registre doit se lire comme la lettre.
 */
public record PeriodeDeValidite(LocalDate du, LocalDate au) {

    public PeriodeDeValidite {
        if (du == null) {
            throw new AutorisationIaInvalide("refus.domaine.plateforme.autorisation-porte-debut-periode-validite",
                    "Une autorisation porte le début de sa période de validité.");
        }
        if (au != null && au.isBefore(du)) {
            throw new AutorisationIaInvalide("refus.domaine.plateforme.fin-validite-autorisation-precede-debut",
                    "La fin de validité d'une autorisation ne précède pas son début.");
        }
    }

    public boolean couvre(LocalDate jour) {
        return !jour.isBefore(du) && (au == null || !jour.isAfter(au));
    }

    public Optional<LocalDate> fin() {
        return Optional.ofNullable(au);
    }
}
