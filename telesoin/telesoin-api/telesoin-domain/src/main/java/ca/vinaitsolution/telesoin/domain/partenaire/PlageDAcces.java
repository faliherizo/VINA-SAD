package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;

/**
 * Une plage horaire pendant laquelle les comptes d'un type de prestataire ouvrent le portail (critère 8.3,
 * ADR-0141), à l'heure de l'établissement : des jours de la semaine, de la première minute à la dernière, comprises.
 * {@code 00:00} à {@code 23:59} couvre la journée entière.
 */
public record PlageDAcces(Set<DayOfWeek> jours, LocalTime debut, LocalTime fin) {

    public PlageDAcces {
        if (jours == null || jours.isEmpty() || debut == null || fin == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.plage-nomme-jours-debut-fin",
                    "Une plage d'accès nomme ses jours, sa première et sa dernière minute.");
        }
        if (fin.isBefore(debut)) {
            throw new RegleMetierViolee("refus.domaine.partenaire.plage-finit-apres-debut",
                    "Une plage d'accès finit après son début, le même jour.");
        }
        jours = Set.copyOf(EnumSet.copyOf(jours));
        debut = debut.withSecond(0).withNano(0);
        fin = fin.withSecond(0).withNano(0);
    }

    /** Vrai si cet instant, à l'heure de l'établissement, tombe dans la plage. */
    public boolean couvre(LocalDateTime heureLocale) {
        LocalTime minute = heureLocale.toLocalTime().withSecond(0).withNano(0);
        return jours.contains(heureLocale.getDayOfWeek()) && !minute.isBefore(debut) && !minute.isAfter(fin);
    }
}
