package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * La règle de récurrence d'une intervention (critère 5.2, ADR-0040), sous-ensemble <strong>borné</strong>
 * de la règle RFC 5545 : tous les n jours, ou toutes les n semaines certains jours, jusqu'à une date ou un
 * nombre d'occurrences.
 *
 * <p>Bornée parce que ses occurrences sont matérialisées d'un coup, chacune avec ses participants et ses
 * conflits contrôlés : une règle sans fin ne se matérialise pas, et une série de plusieurs années
 * planifierait sur des horaires que personne n'a encore fixés. L'horizon est d'un an à compter du premier
 * jour, et de {@value #NOMBRE_MAXIMAL} occurrences au plus.
 *
 * <p>Seuls comptent les jours qui répondent à la règle : un premier jour qui n'est pas parmi les jours de
 * la semaine choisis n'est pas une occurrence (à la différence de la RFC, où il en est toujours une).
 *
 * @param jusquAu dernier jour possible, compris; ou {@code null} si la règle est bornée par {@code nombre}
 * @param nombre  nombre d'occurrences; ou {@code null} si la règle est bornée par {@code jusquAu}
 */
public record RegleDeRecurrence(FrequenceDeRecurrence frequence, int intervalle, Set<DayOfWeek> jours,
                                LocalDate jusquAu, Integer nombre) {

    /** Un an : au-delà, les horaires sur lesquels on planifie ne sont pas encore connus. */
    public static final int HORIZON_EN_JOURS = 366;
    public static final int NOMBRE_MAXIMAL = 200;
    static final int INTERVALLE_MAXIMAL = 52;
    private static final DateTimeFormatter AAAAMMJJ = DateTimeFormatter.BASIC_ISO_DATE;

    public RegleDeRecurrence {
        if (frequence == null) {
            throw new RegleMetierViolee("refus.domaine.planification.recurrence-frequence-chaque-jour-chaque-semaine",
                    "Une récurrence a une fréquence : chaque jour ou chaque semaine.");
        }
        if (intervalle < 1 || intervalle > INTERVALLE_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.planification.intervalle-recurrence-va-1",
                    "L'intervalle d'une récurrence va de 1 à {{intervalleMaximal}}.",
                    ParametreDeRefus.texte("intervalleMaximal", String.valueOf(INTERVALLE_MAXIMAL)));
        }
        jours = jours == null || jours.isEmpty() ? Set.of() : Set.copyOf(EnumSet.copyOf(jours));
        if (frequence == FrequenceDeRecurrence.HEBDOMADAIRE && jours.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.planification.recurrence-hebdomadaire-nomme-moins-jour-semaine",
                    "Une récurrence hebdomadaire nomme au moins un jour de la semaine.");
        }
        if (frequence == FrequenceDeRecurrence.QUOTIDIENNE && !jours.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.planification.recurrence-quotidienne-choisit-jours-semaine",
                    "Une récurrence quotidienne ne choisit pas de jours de la semaine.");
        }
        if ((jusquAu == null) == (nombre == null)) {
            throw new RegleMetierViolee("refus.domaine.planification.recurrence-bornee-date-fin-nombre-occurrences",
                    "Une récurrence est bornée par une date de fin ou par un nombre "
                    + "d'occurrences, l'un ou l'autre.");
        }
        if (nombre != null && (nombre < 1 || nombre > NOMBRE_MAXIMAL)) {
            throw new RegleMetierViolee("refus.domaine.planification.recurrence-compte-1-occurrences",
                    "Une récurrence compte de 1 à {{nombreMaximal}} occurrences.",
                    ParametreDeRefus.texte("nombreMaximal", String.valueOf(NOMBRE_MAXIMAL)));
        }
    }

    /** Les jours des occurrences à compter du premier jour, dans l'ordre; au moins un, dans l'horizon. */
    public List<LocalDate> jours(LocalDate premierJour) {
        LocalDate horizon = premierJour.plusDays(HORIZON_EN_JOURS - 1L);
        if (jusquAu != null && (jusquAu.isBefore(premierJour) || jusquAu.isAfter(horizon))) {
            throw new RegleMetierViolee("refus.domaine.planification.date-fin-recurrence-suit-son-premier-jour-an",
                    "La date de fin d'une récurrence suit son premier jour, d'un an au plus.");
        }
        LocalDate dernier = jusquAu == null ? horizon : jusquAu;
        int plafond = nombre == null ? NOMBRE_MAXIMAL : nombre;
        List<LocalDate> resultat = frequence == FrequenceDeRecurrence.QUOTIDIENNE
                ? quotidiens(premierJour, dernier, plafond) : hebdomadaires(premierJour, dernier, plafond);
        if (nombre != null && resultat.size() < nombre) {
            throw new RegleMetierViolee("refus.domaine.planification.ces-occurrences-depassent-an-reduisez-leur-nombre",
                    "Ces {{nombre}} occurrences dépassent un an : réduisez leur nombre ou l'intervalle.",
                    ParametreDeRefus.texte("nombre", String.valueOf(nombre)));
        }
        if (resultat.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.planification.recurrence-donne-aucune-occurrence-verifiez-ses",
                    "Cette récurrence ne donne aucune occurrence : vérifiez ses jours et sa fin.");
        }
        return List.copyOf(resultat);
    }

    private List<LocalDate> quotidiens(LocalDate premier, LocalDate dernier, int plafond) {
        List<LocalDate> resultat = new ArrayList<>();
        for (LocalDate jour = premier; !jour.isAfter(dernier) && resultat.size() < plafond;
             jour = jour.plusDays(intervalle)) {
            resultat.add(jour);
        }
        return resultat;
    }

    private List<LocalDate> hebdomadaires(LocalDate premier, LocalDate dernier, int plafond) {
        List<LocalDate> resultat = new ArrayList<>();
        List<DayOfWeek> ordonnes = jours.stream().sorted().toList();
        for (LocalDate lundi = premier.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
             !lundi.isAfter(dernier) && resultat.size() < plafond; lundi = lundi.plusWeeks(intervalle)) {
            for (DayOfWeek jour : ordonnes) {
                LocalDate candidat = lundi.plusDays(jour.getValue() - 1L);
                if (!candidat.isBefore(premier) && !candidat.isAfter(dernier) && resultat.size() < plafond) {
                    resultat.add(candidat);
                }
            }
        }
        return resultat;
    }

    /** La règle au format RFC 5545 (iCalendar), pour l'échange avec un agenda externe. */
    public String rfc5545() {
        StringBuilder regle = new StringBuilder("FREQ=").append(frequence.rfc5545())
                .append(";INTERVAL=").append(intervalle);
        if (!jours.isEmpty()) {
            regle.append(";BYDAY=").append(jours.stream().sorted()
                    .map(jour -> jour.name().substring(0, 2)).collect(Collectors.joining(",")));
        }
        Optional.ofNullable(jusquAu).ifPresent(fin -> regle.append(";UNTIL=").append(AAAAMMJJ.format(fin)));
        Optional.ofNullable(nombre).ifPresent(compte -> regle.append(";COUNT=").append(compte));
        return regle.toString();
    }
}
