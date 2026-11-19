package ca.vinaitsolution.telesoin.application.horaire;

import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueAbsenceDuJour;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VueJour;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VuePeriode;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires.VuePlage;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.horaire.PlageDuJour;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Passage des instants calculés aux heures locales qu'un écran montre (ADR-0033) : une journée se lit de
 * minuit à minuit au fuseau de l'établissement, et un quart de nuit paraît sur les deux jours qu'il
 * touche. Le statut du jour se déduit du temps prévu et du temps disponible, jamais d'une couleur.
 */
final class MiseEnFormeDesHoraires {

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.CANADA_FRENCH);
    private static final DateTimeFormatter DATE_ET_HEURE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final ZoneId fuseau;
    private final Function<IdentifiantValeur, String> libelleDuType;

    MiseEnFormeDesHoraires(ZoneId fuseau, Function<IdentifiantValeur, String> libelleDuType) {
        this.fuseau = fuseau;
        this.libelleDuType = libelleDuType;
    }

    /** Le jour en toutes lettres : « lundi 23 novembre ». */
    static String libelleDuJour(LocalDate date) {
        return date.format(JOUR);
    }

    static String heure(LocalTime heure) {
        return heure.format(HEURE);
    }

    static VuePlage plage(PlageDuJour plage) {
        return new VuePlage(heure(plage.debut()), heure(plage.fin()), plage.chevaucheMinuit(), plage.pauses().stream()
                .map(pause -> new VuesDesHoraires.VuePause(heure(pause.debut()), heure(pause.fin()))).toList());
    }

    /** « 12 h 30 » : une durée lisible, à la minute. */
    static String duree(Duration duree) {
        long minutes = duree.toMinutes();
        return "%d h %02d".formatted(minutes / 60, minutes % 60);
    }

    /** Une période entière en heures locales : « 2026-11-23 13:00 → 2026-11-23 15:00 ». */
    String periode(Intervalle periode) {
        return local(periode.debut()).format(DATE_ET_HEURE) + " → " + local(periode.fin()).format(DATE_ET_HEURE);
    }

    /** La journée de cette date, de minuit à minuit au fuseau de l'établissement. */
    Intervalle journee(LocalDate date) {
        return new Intervalle(date.atStartOfDay(fuseau).toInstant(), date.plusDays(1).atStartOfDay(fuseau).toInstant());
    }

    /** Le jour d'un intervenant, lu sur sa disponibilité calculée. */
    VueJour jour(LocalDate date, DisponibiliteEffective disponibilite) {
        Intervalle journee = journee(date);
        List<Intervalle> prevues = dans(disponibilite.prevues(), journee);
        List<Intervalle> disponibles = dans(disponibilite.disponibles(), journee);
        List<VueAbsenceDuJour> absences = disponibilite.absencesSur(journee).stream()
                .flatMap(absence -> absence.periode().inter(journee).stream()
                        .map(periode -> new VueAbsenceDuJour(libelleDuType.apply(absence.type()),
                                heureDansLaJournee(periode.debut(), date), heureDansLaJournee(periode.fin(), date))))
                .toList();
        String statut = statut(prevues, disponibles, !absences.isEmpty());
        return new VueJour(date, libelleDuJour(date), statut, libelleDuStatut(statut),
                disponibles.stream().map(periode -> new VuePeriode(heureDansLaJournee(periode.debut(), date),
                        heureDansLaJournee(periode.fin(), date))).toList(), absences);
    }

    static String statut(List<Intervalle> prevues, List<Intervalle> disponibles, boolean absent) {
        if (prevues.isEmpty()) {
            return absent ? VuesDesHoraires.ABSENT : VuesDesHoraires.AUCUN_QUART;
        }
        if (disponibles.isEmpty()) {
            return VuesDesHoraires.ABSENT;
        }
        return Intervalle.total(disponibles).compareTo(Intervalle.total(prevues)) < 0 ? VuesDesHoraires.PARTIEL
                : VuesDesHoraires.DISPONIBLE;
    }

    static String libelleDuStatut(String statut) {
        return switch (statut) {
            case VuesDesHoraires.DISPONIBLE -> "Disponible";
            case VuesDesHoraires.PARTIEL -> "Disponible en partie";
            case VuesDesHoraires.ABSENT -> "Absent";
            default -> "Aucun quart prévu";
        };
    }

    private static List<Intervalle> dans(List<Intervalle> periodes, Intervalle journee) {
        return periodes.stream().flatMap(periode -> periode.inter(journee).stream()).toList();
    }

    /** L'heure locale d'un instant de la journée; la fin de journée s'écrit « 24:00 ». */
    private String heureDansLaJournee(Instant instant, LocalDate date) {
        ZonedDateTime local = local(instant);
        return local.toLocalDate().isAfter(date) ? "24:00" : local.format(HEURE);
    }

    private ZonedDateTime local(Instant instant) {
        return instant.atZone(fuseau);
    }
}
