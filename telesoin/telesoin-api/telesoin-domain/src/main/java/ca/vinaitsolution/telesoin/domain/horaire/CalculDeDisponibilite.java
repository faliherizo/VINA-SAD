package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Calcul de la disponibilité effective d'un intervenant sur des jours civils de l'établissement
 * (critère 5.1 du Devis, ADR-0033). Fonction pure : ni horloge, ni base, ni fuseau implicite — tout est
 * donné, et le même appel rend toujours le même résultat.
 *
 * <p>L'ordre des règles :
 * <ol>
 *   <li>pour chaque jour, les plages qui y <em>commencent</em> : celles de l'exception active de ce jour
 *       si elle existe, sinon les quarts de la version d'horaire en vigueur ce jour-là — un horaire qui
 *       change en cours de période s'applique donc jour par jour;</li>
 *   <li>la veille du premier jour est lue aussi : son quart de nuit déborde sur la fenêtre;</li>
 *   <li>les plages deviennent des instants au fuseau de l'établissement, pauses retirées;</li>
 *   <li>les absences actives sont retirées, et tout est rogné à la fenêtre.</li>
 * </ol>
 */
public final class CalculDeDisponibilite {

    private CalculDeDisponibilite() {
    }

    /** L'horaire, les exceptions et les absences connus d'un intervenant. */
    public record Donnees(String intervenant, List<HoraireType> versions, Collection<ExceptionDHoraire> exceptions,
                          Collection<Absence> absences) {
    }

    /** La disponibilité du premier au dernier jour inclus, au fuseau donné. */
    public static DisponibiliteEffective calculer(Donnees donnees, ZoneId fuseau, LocalDate du, LocalDate au) {
        if (du == null || au == null || au.isBefore(du)) {
            throw new RegleMetierViolee("refus.domaine.horaire.periode-disponibilite-va-jour-meme-jour-jour",
                    "La période de disponibilité va d'un jour au même jour ou à un jour suivant.");
        }
        Intervalle fenetre = new Intervalle(du.atStartOfDay(fuseau).toInstant(),
                au.plusDays(1).atStartOfDay(fuseau).toInstant());
        Map<LocalDate, ExceptionDHoraire> exceptions = donnees.exceptions().stream()
                .filter(ExceptionDHoraire::estActive)
                .collect(Collectors.toMap(ExceptionDHoraire::date, Function.identity(), (premiere, autre) -> autre));
        List<Intervalle> travail = new ArrayList<>();
        for (LocalDate jour = du.minusDays(1); !jour.isAfter(au); jour = jour.plusDays(1)) {
            for (PlageDuJour plage : plagesDu(jour, donnees.versions(), exceptions)) {
                travail.addAll(plage.travailLe(jour, fuseau));
            }
        }
        List<Intervalle> prevues = rogner(Intervalle.fusionner(travail), fenetre);
        List<DisponibiliteEffective.AbsenceSurLaPeriode> absences = donnees.absences().stream()
                .filter(Absence::estActive)
                .flatMap(absence -> absence.periode().inter(fenetre).stream()
                        .map(periode -> new DisponibiliteEffective.AbsenceSurLaPeriode(absence.identifiant(),
                                absence.type(), periode)))
                .sorted(java.util.Comparator.comparing(absence -> absence.periode().debut()))
                .toList();
        List<Intervalle> disponibles = Intervalle.soustraire(prevues,
                absences.stream().map(DisponibiliteEffective.AbsenceSurLaPeriode::periode).toList());
        return new DisponibiliteEffective(donnees.intervenant(), fenetre, prevues, disponibles, absences);
    }

    private static List<PlageDuJour> plagesDu(LocalDate jour, List<HoraireType> versions,
                                              Map<LocalDate, ExceptionDHoraire> exceptions) {
        ExceptionDHoraire exception = exceptions.get(jour);
        if (exception != null) {
            return exception.plages();
        }
        Optional<HoraireType> version = HoraireType.enVigueurLe(versions, jour);
        return version.map(horaire -> horaire.quartsDu(jour.getDayOfWeek()).stream().map(Quart::plage).toList())
                .orElse(List.of());
    }

    private static List<Intervalle> rogner(List<Intervalle> periodes, Intervalle fenetre) {
        return periodes.stream().flatMap(periode -> periode.inter(fenetre).stream()).toList();
    }
}
