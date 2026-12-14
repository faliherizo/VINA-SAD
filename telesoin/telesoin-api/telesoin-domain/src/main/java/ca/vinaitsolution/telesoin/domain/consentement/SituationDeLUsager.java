package ca.vinaitsolution.telesoin.domain.consentement;

import java.time.LocalDate;
import java.time.Period;
import java.util.Objects;

/**
 * Ce qui décide si l'usager agit lui-même au portail, ou par un représentant (US-646, ADR-0263) : son âge au jour de
 * l'établissement, le seuil que l'établissement retient, et l'inaptitude consignée à sa fiche.
 *
 * @param age   l'âge révolu de l'usager, en années
 * @param seuil le seuil d'âge du compte de l'usager retenu par l'établissement
 * @param inapte vrai si une inaptitude est consignée à la fiche et n'est pas levée
 */
public record SituationDeLUsager(int age, SeuilDAge seuil, boolean inapte) {

    public SituationDeLUsager {
        Objects.requireNonNull(seuil, "seuil");
    }

    /** La situation de l'usager né ce jour, à ce jour de l'établissement. */
    public static SituationDeLUsager de(LocalDate naissance, LocalDate aujourdhui, SeuilDAge seuil, boolean inapte) {
        return new SituationDeLUsager(Math.max(0, Period.between(naissance, aujourdhui).getYears()), seuil, inapte);
    }

    /** Vrai tant que l'usager n'a pas atteint le seuil : il n'a pas son propre compte. */
    public boolean sousLeSeuil() {
        return age < seuil.ans();
    }
}
