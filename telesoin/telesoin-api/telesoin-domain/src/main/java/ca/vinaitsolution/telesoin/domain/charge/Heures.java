package ca.vinaitsolution.telesoin.domain.charge;

/**
 * Temps planifié et temps réalisé, en minutes, et le nombre d'activités qui les composent (critère 5.9). Valeur
 * immuable : on l'augmente d'une activité en en obtenant une nouvelle.
 *
 * <p>Les minutes <strong>directes</strong> sont la part passée avec l'usager : celles des activités dont le mode
 * d'intervention porte l'attribut « direct » (ADR-0045, décision 3) — l'établissement le règle à son référentiel.
 */
public record Heures(long minutesPlanifiees, long minutesRealisees, int activites, long directesPlanifiees,
                     long directesRealisees) {

    public static final Heures AUCUNE = new Heures(0, 0, 0);

    /** Des heures dont aucune n'est directe. */
    public Heures(long minutesPlanifiees, long minutesRealisees, int activites) {
        this(minutesPlanifiees, minutesRealisees, activites, 0, 0);
    }

    /**
     * @param directe vrai si le mode de l'activité est direct avec l'usager
     */
    public Heures plus(ActiviteDeTravail activite, boolean directe) {
        long planifiees = activite.minutesPlanifiees();
        long realisees = activite.minutesRealisees();
        return new Heures(minutesPlanifiees + planifiees, minutesRealisees + realisees, activites + 1,
                directesPlanifiees + (directe ? planifiees : 0), directesRealisees + (directe ? realisees : 0));
    }

    public Heures plus(Heures autres) {
        return new Heures(minutesPlanifiees + autres.minutesPlanifiees, minutesRealisees + autres.minutesRealisees,
                activites + autres.activites, directesPlanifiees + autres.directesPlanifiees,
                directesRealisees + autres.directesRealisees);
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
