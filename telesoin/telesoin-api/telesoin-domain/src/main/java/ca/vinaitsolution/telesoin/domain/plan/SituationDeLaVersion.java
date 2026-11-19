package ca.vinaitsolution.telesoin.domain.plan;

/**
 * Situation d'une version à une date donnée, calculée par sa date d'entrée en vigueur et par celles
 * des versions qui la suivent (critère 4.11). Jamais saisie : « en vigueur » ne veut dire ni signé ni
 * approuvé — la signature relève du critère 4.8.
 */
public enum SituationDeLaVersion {

    /** La plus récente des versions dont la date d'entrée en vigueur est arrivée. */
    EN_VIGUEUR("En vigueur"),
    /** Sa date d'entrée en vigueur n'est pas encore arrivée. */
    A_VENIR("À venir"),
    /** Une version plus récente est entrée en vigueur depuis. */
    REMPLACEE("Remplacée");

    private final String enClair;

    SituationDeLaVersion(String enClair) {
        this.enClair = enClair;
    }

    public String enClair() {
        return enClair;
    }
}
