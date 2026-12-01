package ca.vinaitsolution.telesoin.domain.rapport;

import java.time.Duration;

/**
 * Les tranches de la répartition de la durée d'attente (ADR-0175), en jours révolus, bornes comprises.
 *
 * <p>Bornes de présentation, non des cibles : elles découpent la série pour qu'on voie combien d'usagers attendent
 * longtemps, là où une moyenne les noie. À valider par l'organisme, qui peut préférer celles de ses propres tableaux.
 */
public enum TrancheDAttente {

    JUSQU_A_30_JOURS("jusqu_a_30_jours", 30),
    DE_31_A_90_JOURS("de_31_a_90_jours", 90),
    DE_91_A_180_JOURS("de_91_a_180_jours", 180),
    DE_181_A_365_JOURS("de_181_a_365_jours", 365),
    PLUS_DE_365_JOURS("plus_de_365_jours", Long.MAX_VALUE);

    private final String colonne;
    private final long jusquA;

    TrancheDAttente(String colonne, long jusquA) {
        this.colonne = colonne;
        this.jusquA = jusquA;
    }

    /** Le nom de la colonne du rapport qui compte la tranche. */
    public String colonne() {
        return colonne;
    }

    /** La tranche d'une attente, comptée en jours révolus. */
    public static TrancheDAttente de(Duration attente) {
        long jours = attente.toDays();
        return java.util.Arrays.stream(values()).filter(tranche -> jours <= tranche.jusquA).findFirst()
                .orElse(PLUS_DE_365_JOURS);
    }
}
