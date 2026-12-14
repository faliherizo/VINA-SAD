package ca.vinaitsolution.telesoin.domain.usager;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Qui fait un geste sur la représentation ou l'inaptitude, quand, et quel jour c'est dans l'établissement (US-646) :
 * les échéances et les constats se comparent au jour de l'établissement, non au jour UTC.
 */
public record GesteDuPersonnel(String par, Instant le, LocalDate jour) {

    public GesteDuPersonnel {
        Objects.requireNonNull(par, "par");
        Objects.requireNonNull(le, "le");
        Objects.requireNonNull(jour, "jour");
    }
}
