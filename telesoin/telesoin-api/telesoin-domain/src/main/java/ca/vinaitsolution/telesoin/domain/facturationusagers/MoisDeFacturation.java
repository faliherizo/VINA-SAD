package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;

/**
 * Le mois civil d'un relevé de facturation (US-630, ADR-0250), écrit {@code AAAA-MM}.
 *
 * <p>Les jours sont ceux du calendrier de l'établissement : l'adaptateur qui lit les suivis convertit les instants
 * dans son fuseau, jamais dans celui du serveur.
 */
public record MoisDeFacturation(YearMonth valeur) implements Comparable<MoisDeFacturation> {

    public MoisDeFacturation {
        if (valeur == null || valeur.getYear() < 2000 || valeur.getYear() > 2200) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.mois-borne",
                    "Un mois de facturation est compris entre 2000 et 2200.");
        }
    }

    /** Le mois écrit {@code AAAA-MM}; toute autre écriture est refusée. */
    public static MoisDeFacturation de(String texte) {
        try {
            return new MoisDeFacturation(YearMonth.parse(texte == null ? "" : texte.strip()));
        } catch (DateTimeException illisible) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.mois-illisible",
                    "Un mois de facturation s'écrit AAAA-MM.");
        }
    }

    /** Le mois qui contient ce jour. */
    public static MoisDeFacturation contenant(LocalDate jour) {
        return new MoisDeFacturation(YearMonth.from(jour));
    }

    public LocalDate premierJour() {
        return valeur.atDay(1);
    }

    public LocalDate dernierJour() {
        return valeur.atEndOfMonth();
    }

    public MoisDeFacturation precedent() {
        return new MoisDeFacturation(valeur.minusMonths(1));
    }

    public boolean contient(LocalDate jour) {
        return YearMonth.from(jour).equals(valeur);
    }

    public boolean estApres(MoisDeFacturation autre) {
        return valeur.isAfter(autre.valeur);
    }

    @Override
    public int compareTo(MoisDeFacturation autre) {
        return valeur.compareTo(autre.valeur);
    }

    @Override
    public String toString() {
        return valeur.toString();
    }
}
