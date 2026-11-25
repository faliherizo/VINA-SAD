package ca.vinaitsolution.telesoin.domain.facturation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

/** L'unité d'une quantité facturée, et sa conversion dans l'unité du tarif (critère 9.1, ADR-0110). */
public enum UniteFacturee {
    CELLE_DU_TARIF(1, null),
    HEURE(1, UniteDeTarif.HEURE),
    QUART_D_HEURE(4, UniteDeTarif.HEURE),
    MINUTE(60, UniteDeTarif.HEURE),
    VISITE(1, UniteDeTarif.VISITE);

    /** Une conversion garde six décimales, pour que le montant au tarif reste juste au cent. */
    private static final int PRECISION = 6;
    private final int parUnite;
    private final UniteDeTarif tarif;

    UniteFacturee(int parUnite, UniteDeTarif tarif) {
        this.parUnite = parUnite;
        this.tarif = tarif;
    }

    Optional<UniteDeTarif> tarif() {
        return Optional.ofNullable(tarif);
    }

    BigDecimal convertir(BigDecimal quantite) {
        return parUnite == 1 ? quantite
                : quantite.divide(BigDecimal.valueOf(parUnite), PRECISION, RoundingMode.HALF_UP).stripTrailingZeros();
    }
}
