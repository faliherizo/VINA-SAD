package ca.vinaitsolution.telesoin.domain.rapport;

/**
 * La statistique d'un indicateur à laquelle une cible se compare (ADR-0175) : le nombre d'usagers en attente, ou,
 * pour la durée de l'attente, sa moyenne, sa médiane ou son 90e percentile.
 */
public enum StatistiqueCiblee {
    NOMBRE,
    MOYENNE,
    MEDIANE,
    PERCENTILE_90
}
