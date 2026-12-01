package ca.vinaitsolution.telesoin.domain.rapport;

import java.util.List;

/**
 * Les indicateurs des cibles de Santé Québec applicables au SAD (addenda 1, Q33; ADR-0175) : le nombre d'usagers en
 * attente d'un premier service, et la durée de cette attente. Chacun est lu par un rapport du catalogue et se
 * compare à une cible dans son unité, sur les statistiques qu'il admet.
 *
 * <p>Toutes deux sont des cibles « au plus » : moins d'usagers en attente et une attente plus courte valent mieux.
 */
public enum IndicateurCible {

    USAGERS_EN_ATTENTE(TypeRapport.USAGERS_EN_ATTENTE_PREMIER_SERVICE, Unite.USAGERS,
            List.of(StatistiqueCiblee.NOMBRE)),
    DUREE_DE_L_ATTENTE(TypeRapport.DUREE_ATTENTE_PREMIER_SERVICE, Unite.JOURS,
            List.of(StatistiqueCiblee.MOYENNE, StatistiqueCiblee.MEDIANE, StatistiqueCiblee.PERCENTILE_90));

    /** L'unité d'une cible : un nombre d'usagers ou un nombre de jours. */
    public enum Unite {
        USAGERS,
        JOURS
    }

    private final TypeRapport rapport;
    private final Unite unite;
    private final List<StatistiqueCiblee> statistiques;

    IndicateurCible(TypeRapport rapport, Unite unite, List<StatistiqueCiblee> statistiques) {
        this.rapport = rapport;
        this.unite = unite;
        this.statistiques = List.copyOf(statistiques);
    }

    public TypeRapport rapport() {
        return rapport;
    }

    public Unite unite() {
        return unite;
    }

    public List<StatistiqueCiblee> statistiques() {
        return statistiques;
    }

    public boolean admet(StatistiqueCiblee statistique) {
        return statistiques.contains(statistique);
    }
}
