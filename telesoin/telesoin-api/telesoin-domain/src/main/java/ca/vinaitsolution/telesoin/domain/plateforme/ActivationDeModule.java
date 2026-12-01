package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Période pendant laquelle un module est offert à un tenant : du {@code du} inclus au {@code au}
 * exclu, ouverte si {@code au} est absent (RG-104-3).
 */
public record ActivationDeModule(CleDeModule cle, LocalDate du, LocalDate au) {

    public ActivationDeModule {
        if (cle == null || du == null) {
            throw new RegleMetierViolee("refus.domaine.plateforme.activation-porte-module-date-effet",
                    "Une activation porte un module et une date d'effet.");
        }
        if (au != null && !au.isAfter(du)) {
            throw new RegleMetierViolee("refus.domaine.plateforme.fin-activation-suit-debut-module",
                    "La fin d'une activation suit son début (module « {{cle}} »).",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
    }

    public boolean estActiveLe(LocalDate jour) {
        return !jour.isBefore(du) && (au == null || jour.isBefore(au));
    }

    /** Active ce jour-là ou à une date ultérieure. */
    boolean estActiveDepuis(LocalDate jour) {
        return au == null || jour.isBefore(au);
    }

    public Optional<LocalDate> fin() {
        return Optional.ofNullable(au);
    }
}
