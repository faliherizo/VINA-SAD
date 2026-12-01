package ca.vinaitsolution.telesoin.domain.rapport;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Moyenne, médiane, 90e percentile et répartition par tranche d'une série de durées d'attente, en jours à une
 * décimale (addenda 1, Q33; ADR-0175). Mêmes percentiles interpolés que les délais des demandes (critère 2.3,
 * {@link StatistiquesDeDelais}) : un chiffre de l'un se recoupe avec l'autre.
 *
 * @param parTranche le nombre de durées de chaque tranche, dans l'ordre de {@link TrancheDAttente}
 */
public record StatistiquesDAttente(int nombre, BigDecimal moyenneJours, BigDecimal medianeJours,
                                   BigDecimal percentile90Jours, List<Integer> parTranche) {

    private static final BigDecimal SECONDES_PAR_JOUR = BigDecimal.valueOf(86_400);

    public StatistiquesDAttente {
        parTranche = List.copyOf(parTranche);
    }

    /** Les statistiques d'une série; une série vide n'a ni moyenne ni médiane, et le dit par un nombre nul. */
    public static StatistiquesDAttente de(List<Duration> attentes) {
        List<Integer> parTranche = new ArrayList<>(Collections.nCopies(TrancheDAttente.values().length, 0));
        if (attentes.isEmpty()) {
            return new StatistiquesDAttente(0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, parTranche);
        }
        for (Duration attente : attentes) {
            int rang = TrancheDAttente.de(attente).ordinal();
            parTranche.set(rang, parTranche.get(rang) + 1);
        }
        List<Long> secondes = attentes.stream().map(Duration::toSeconds).sorted().toList();
        double moyenne = secondes.stream().mapToLong(Long::longValue).average().orElseThrow();
        return new StatistiquesDAttente(secondes.size(), jours(moyenne),
                jours(StatistiquesDeDelais.percentile(secondes, 0.5)),
                jours(StatistiquesDeDelais.percentile(secondes, 0.9)), parTranche);
    }

    /** La statistique à laquelle une cible de durée se compare. */
    public BigDecimal valeur(StatistiqueCiblee statistique) {
        return switch (statistique) {
            case NOMBRE -> BigDecimal.valueOf(nombre);
            case MOYENNE -> moyenneJours;
            case MEDIANE -> medianeJours;
            case PERCENTILE_90 -> percentile90Jours;
        };
    }

    /** Une attente en jours, à une décimale : la forme de chaque durée du rapport. */
    public static BigDecimal enJours(Duration attente) {
        return jours(attente.toSeconds());
    }

    private static BigDecimal jours(double secondes) {
        return BigDecimal.valueOf(secondes).divide(SECONDES_PAR_JOUR, 1, RoundingMode.HALF_UP);
    }
}
