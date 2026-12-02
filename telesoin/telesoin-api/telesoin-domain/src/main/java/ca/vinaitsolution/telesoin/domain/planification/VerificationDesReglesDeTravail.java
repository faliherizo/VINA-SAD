package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * L'occurrence ferait franchir à l'intervenant une règle de travail (US-583, ADR-0185) : les écarts, chacun avec sa
 * règle, sa limite et ce qui est prévu. Le travail se compte au jour de début de chaque période, au fuseau de
 * l'établissement; la semaine va du lundi au dimanche; le repos se mesure entre la dernière fin d'un jour précédent
 * et la première période du jour visé, et entre la dernière période du jour visé et la première d'un jour suivant.
 */
final class VerificationDesReglesDeTravail implements VerificationDeConflit {

    @Override
    public Optional<PreuveDeConflit> verifier(Situation situation) {
        TempsDeTravail travail = situation.travail();
        if (travail.regles().sontVides()) {
            return Optional.empty();
        }
        ZoneId fuseau = travail.fuseau();
        List<Intervalle> periodes = Stream.concat(travail.autresPeriodes().stream(), Stream.of(situation.periode()))
                .sorted(Comparator.comparing(Intervalle::debut)).toList();
        LocalDate jour = jourDe(situation.periode(), fuseau);
        List<EcartALaRegleDeTravail> ecarts = new ArrayList<>();
        ReglesDeTravail regles = travail.regles();
        regles.reposMinimal().ifPresent(minimum -> repos(periodes, jour, fuseau, minimum, ecarts));
        regles.maximumParJour().ifPresent(maximum -> maximum(RegleDeTravail.HEURES_PAR_JOUR, maximum, jour,
                total(periodes, fuseau, jour, jour), ecarts));
        regles.maximumParSemaine().ifPresent(maximum -> {
            LocalDate lundi = jour.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            maximum(RegleDeTravail.HEURES_PAR_SEMAINE, maximum, lundi, total(periodes, fuseau, lundi,
                    lundi.plusDays(6)), ecarts);
        });
        return ecarts.isEmpty() ? Optional.empty() : Optional.of(PreuveDeConflit.ecarts(ecarts));
    }

    private static void maximum(RegleDeTravail regle, Duration maximum, LocalDate jour, Duration prevu,
                                List<EcartALaRegleDeTravail> ecarts) {
        if (prevu.compareTo(maximum) > 0) {
            ecarts.add(new EcartALaRegleDeTravail(regle, maximum, prevu, jour));
        }
    }

    /** Le plus court des deux repos qui bordent le jour visé, s'il est sous le minimum. */
    private static void repos(List<Intervalle> periodes, LocalDate jour, ZoneId fuseau, Duration minimum,
                              List<EcartALaRegleDeTravail> ecarts) {
        List<Intervalle> duJour = periodes.stream().filter(periode -> jourDe(periode, fuseau).equals(jour)).toList();
        Optional<Duration> avant = periodes.stream().filter(periode -> jourDe(periode, fuseau).isBefore(jour))
                .map(Intervalle::fin).max(Comparator.naturalOrder())
                .map(fin -> Duration.between(fin, duJour.getFirst().debut()));
        Optional<Duration> apres = periodes.stream().filter(periode -> jourDe(periode, fuseau).isAfter(jour))
                .map(Intervalle::debut).min(Comparator.naturalOrder())
                .map(debut -> Duration.between(finDuJour(duJour), debut));
        Stream.of(avant, apres).flatMap(Optional::stream).filter(repos -> repos.compareTo(minimum) < 0)
                .min(Comparator.naturalOrder())
                .ifPresent(repos -> ecarts.add(new EcartALaRegleDeTravail(RegleDeTravail.REPOS_MINIMAL, minimum,
                        repos, jour)));
    }

    private static java.time.Instant finDuJour(List<Intervalle> duJour) {
        return duJour.stream().map(Intervalle::fin).max(Comparator.naturalOrder()).orElseThrow();
    }

    private static Duration total(List<Intervalle> periodes, ZoneId fuseau, LocalDate du, LocalDate au) {
        return periodes.stream().filter(periode -> {
            LocalDate jour = jourDe(periode, fuseau);
            return !jour.isBefore(du) && !jour.isAfter(au);
        }).map(Intervalle::duree).reduce(Duration.ZERO, Duration::plus);
    }

    private static LocalDate jourDe(Intervalle periode, ZoneId fuseau) {
        return periode.debut().atZone(fuseau).toLocalDate();
    }
}
