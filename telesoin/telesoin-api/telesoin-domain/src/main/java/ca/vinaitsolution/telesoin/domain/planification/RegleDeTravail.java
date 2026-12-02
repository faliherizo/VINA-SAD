package ca.vinaitsolution.telesoin.domain.planification;

/**
 * Les règles de travail que l'assignation contrôle (US-583, ADR-0185). Énumération technique : chacune est un calcul
 * du domaine; ce que l'établissement règle, ce sont leurs seuils.
 */
public enum RegleDeTravail {

    /** Repos minimal entre deux journées de travail. */
    REPOS_MINIMAL,
    /** Heures maximales dans une journée. */
    HEURES_PAR_JOUR,
    /** Heures maximales dans une semaine, du lundi au dimanche. */
    HEURES_PAR_SEMAINE
}
