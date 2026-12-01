package ca.vinaitsolution.telesoin.domain.rapport;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.util.List;

/**
 * Moyenne, médiane et percentiles d'une série de délais, en heures (critère 2.3 du Devis).
 *
 * <p>La moyenne seule tromperait : une demande restée trois mois sans réponse suffit à la doubler. La
 * médiane dit le délai ordinaire, les 75e et 90e percentiles ce que vivent les usagers qui attendent le
 * plus. Les percentiles sont interpolés entre les deux rangs voisins — la méthode de
 * {@code percentile_cont} des bases SQL —, de sorte que le rapport et une requête de contrôle donnent
 * le même chiffre.
 */
public record StatistiquesDeDelais(int nombre, BigDecimal moyenneHeures, BigDecimal medianeHeures,
                                   BigDecimal percentile75Heures, BigDecimal percentile90Heures) {

    private static final BigDecimal SECONDES_PAR_HEURE = BigDecimal.valueOf(3600);

    /** Les statistiques d'une série; une série vide n'en a aucune, et le dit par des zéros et un nombre nul. */
    public static StatistiquesDeDelais de(List<Duration> delais) {
        if (delais.isEmpty()) {
            return new StatistiquesDeDelais(0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
        List<Long> secondes = delais.stream().map(Duration::toSeconds).sorted().toList();
        double moyenne = secondes.stream().mapToLong(Long::longValue).average().orElseThrow();
        return new StatistiquesDeDelais(secondes.size(), heures(moyenne), heures(percentile(secondes, 0.5)),
                heures(percentile(secondes, 0.75)), heures(percentile(secondes, 0.9)));
    }

    /** Percentile interpolé d'une série triée et non vide, partagé avec {@link StatistiquesDAttente}. */
    static double percentile(List<Long> triees, double fraction) {
        double position = fraction * (triees.size() - 1);
        int bas = (int) Math.floor(position);
        int haut = (int) Math.ceil(position);
        return triees.get(bas) + (position - bas) * (triees.get(haut) - triees.get(bas));
    }

    private static BigDecimal heures(double secondes) {
        return BigDecimal.valueOf(secondes).divide(SECONDES_PAR_HEURE, 1, RoundingMode.HALF_UP);
    }
}
