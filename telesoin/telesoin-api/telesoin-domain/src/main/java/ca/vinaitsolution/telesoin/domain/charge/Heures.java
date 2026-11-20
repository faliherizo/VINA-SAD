package ca.vinaitsolution.telesoin.domain.charge;

/**
 * Temps planifié et temps réalisé, en minutes, et le nombre d'activités qui les composent (critère 5.9). Valeur
 * immuable : on l'augmente d'une activité en en obtenant une nouvelle.
 */
public record Heures(long minutesPlanifiees, long minutesRealisees, int activites) {

    public static final Heures AUCUNE = new Heures(0, 0, 0);

    public Heures plus(ActiviteDeTravail activite) {
        return new Heures(minutesPlanifiees + activite.minutesPlanifiees(),
                minutesRealisees + activite.minutesRealisees(), activites + 1);
    }

    /** Réalisé moins planifié : négatif quand on a rendu moins que prévu. */
    public long ecartEnMinutes() {
        return minutesRealisees - minutesPlanifiees;
    }

    /** Réalisé en pour cent du planifié, arrondi; -1 s'il n'y avait rien de planifié. */
    public long tauxDeRealisation() {
        return minutesPlanifiees > 0 ? Math.round(minutesRealisees * 100.0 / minutesPlanifiees) : -1;
    }
}
