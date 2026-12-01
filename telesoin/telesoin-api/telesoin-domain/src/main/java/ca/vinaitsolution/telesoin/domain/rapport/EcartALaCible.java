package ca.vinaitsolution.telesoin.domain.rapport;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Optional;

/**
 * La comparaison d'une mesure à la cible en vigueur (ADR-0175) : le statut, la cible et l'écart signé — positif quand
 * la mesure dépasse la cible. Les cibles d'attente sont des cibles « au plus » : atteinte tant que la mesure ne la
 * dépasse pas.
 *
 * @param cible la valeur de la cible, vide si elle est à fixer
 * @param ecart la mesure moins la cible, vide si la cible est à fixer
 */
public record EcartALaCible(StatutALaCible statut, Optional<CibleDIndicateur> version, Optional<BigDecimal> cible,
                            Optional<BigDecimal> ecart) {

    /**
     * @param mesure la mesure de l'indicateur; vide si la série ne compte rien (aucune durée sur la période)
     */
    public static EcartALaCible de(Optional<CibleDIndicateur> version, Optional<BigDecimal> mesure) {
        Optional<BigDecimal> cible = version.flatMap(CibleDIndicateur::valeurFixee);
        if (cible.isEmpty()) {
            return new EcartALaCible(StatutALaCible.A_FIXER, version, Optional.empty(), Optional.empty());
        }
        if (mesure.isEmpty()) {
            return new EcartALaCible(StatutALaCible.SANS_MESURE, version, cible, Optional.empty());
        }
        BigDecimal ecart = mesure.get().subtract(cible.get());
        StatutALaCible statut = ecart.signum() > 0 ? StatutALaCible.NON_ATTEINTE : StatutALaCible.ATTEINTE;
        return new EcartALaCible(statut, version, cible, Optional.of(ecart));
    }

    /**
     * Les cellules du rapport : la statistique ciblée, la cible, l'écart signé et le statut. L'écart s'écrit avec son
     * signe (« +1 », « -10.0 ») : il se lit sans couleur.
     */
    public List<String> cellules() {
        return List.of(version.map(v -> v.statistique().name()).orElse(""),
                cible.map(this::texte).orElse(""),
                ecart.map(valeur -> (valeur.signum() > 0 ? "+" : "") + texte(valeur)).orElse(""),
                statut.name());
    }

    /** Des jours à une décimale, comme les durées du rapport; des usagers en nombre entier s'ils le sont. */
    private String texte(BigDecimal valeur) {
        if (version.orElseThrow().indicateur().unite() == IndicateurCible.Unite.JOURS) {
            return valeur.setScale(1, RoundingMode.HALF_UP).toPlainString();
        }
        BigDecimal sansZeros = valeur.stripTrailingZeros();
        return (sansZeros.scale() < 0 ? sansZeros.setScale(0, RoundingMode.UNNECESSARY) : sansZeros).toPlainString();
    }
}
