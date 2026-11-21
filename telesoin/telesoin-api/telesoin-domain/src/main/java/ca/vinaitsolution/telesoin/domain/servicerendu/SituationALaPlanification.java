package ca.vinaitsolution.telesoin.domain.servicerendu;

/**
 * Où en est une occurrence à la planification (ADR-0040 et ADR-0044), telle que le suivi des interventions la
 * lit (critère 5.6 du Devis, ADR-0051) : prévue — déplacée ou non —, tenue par une suspension des services de
 * son usager, ou annulée. Énumération technique : la règle de l'état de l'intervention la lit.
 */
public enum SituationALaPlanification {

    PREVUE,
    SUSPENDUE,
    ANNULEE
}
