package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Set;

/**
 * Les heures de soutien (Devis 14.1 : « de 8 h à 17 h, heure du Québec, les jours ouvrables »; ADR-0105) : une
 * plage quotidienne, du lundi au vendredi, hors des jours fériés. Tout se paramètre — fuseau, plage, jours fériés —
 * parce que les heures de soutien technique du Contrat restent à confirmer (Q-14.2).
 *
 * <p>Les heures se comptent à l'horloge murale du fuseau : un changement d'heure survient la nuit, hors de la plage.
 */
public record CalendrierDeSoutien(ZoneId fuseau, LocalTime ouverture, LocalTime fermeture, JoursFeries joursFeries) {

    public CalendrierDeSoutien {
        if (fuseau == null || ouverture == null || fermeture == null || !ouverture.isBefore(fermeture)) {
            throw new RegleMetierViolee("refus.domaine.billetterie.heures-soutien-ont-fuseau-ouvrent-avant-fermer",
                    "Les heures de soutien ont un fuseau, et ouvrent avant de fermer.");
        }
        joursFeries = joursFeries == null ? JoursFeries.aucun() : joursFeries;
    }

    /** Des heures de soutien aux jours fériés figés. */
    public CalendrierDeSoutien(ZoneId fuseau, LocalTime ouverture, LocalTime fermeture, Set<LocalDate> joursFeries) {
        this(fuseau, ouverture, fermeture, JoursFeries.parmi(joursFeries));
    }

    /** Vrai si l'instant tombe pendant les heures de soutien. */
    public boolean estOuvert(Instant instant) {
        LocalDateTime local = LocalDateTime.ofInstant(instant, fuseau);
        return estOuvrable(local.toLocalDate()) && !local.toLocalTime().isBefore(ouverture)
                && local.toLocalTime().isBefore(fermeture);
    }

    public boolean estOuvrable(LocalDate jour) {
        DayOfWeek semaine = jour.getDayOfWeek();
        return semaine != DayOfWeek.SATURDAY && semaine != DayOfWeek.SUNDAY && !joursFeries.contient(jour);
    }

    /** L'instant où s'achève la durée donnée, comptée en heures de soutien à partir de l'instant donné. */
    public Instant ajouter(Instant depuis, Duration heuresOuvrables) {
        LocalDateTime curseur = LocalDateTime.ofInstant(depuis, fuseau);
        Duration reste = heuresOuvrables;
        while (true) {
            curseur = prochainMomentOuvert(curseur);
            Duration disponible = Duration.between(curseur.toLocalTime(), fermeture);
            if (reste.compareTo(disponible) <= 0) {
                return curseur.plus(reste).atZone(fuseau).toInstant();
            }
            reste = reste.minus(disponible);
            curseur = curseur.toLocalDate().plusDays(1).atTime(ouverture);
        }
    }

    private LocalDateTime prochainMomentOuvert(LocalDateTime moment) {
        LocalDateTime curseur = moment;
        if (!curseur.toLocalTime().isBefore(fermeture)) {
            curseur = curseur.toLocalDate().plusDays(1).atTime(ouverture);
        }
        while (!estOuvrable(curseur.toLocalDate())) {
            curseur = curseur.toLocalDate().plusDays(1).atTime(ouverture);
        }
        return curseur.toLocalTime().isBefore(ouverture) ? curseur.toLocalDate().atTime(ouverture) : curseur;
    }
}
