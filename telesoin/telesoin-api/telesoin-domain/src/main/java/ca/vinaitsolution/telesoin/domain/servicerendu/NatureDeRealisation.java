package ca.vinaitsolution.telesoin.domain.servicerendu;

/**
 * Ce qu'il est advenu d'un service planifié (critère 7.2 du Devis, ADR-0043). Énumération technique : les
 * sept natures que le critère distingue, chacune lue par le code — elle décide si le service porte une
 * réalisation (période, durée, lieu, tâches), s'il faut le justifier et s'il fait écart au rapprochement.
 * Les <strong>libellés</strong> sont ceux du référentiel « statut-de-realisation », dont chaque valeur
 * déclare sa nature : l'établissement les renomme ou en ajoute (« Refusé à la porte », « Refusé au
 * téléphone ») sans livraison.
 */
public enum NatureDeRealisation {

    REALISE("justificationRealise"),
    PARTIELLEMENT_REALISE("justificationPartiellementRealise"),
    NON_REALISE("justificationNonRealise"),
    REFUSE("justificationRefuse"),
    ANNULE("justificationAnnule"),
    REPORTE("justificationReporte"),
    REMPLACE("justificationRemplace");

    private final String parametre;

    NatureDeRealisation(String parametre) {
        this.parametre = parametre;
    }

    /** Le service a eu lieu, en tout ou en partie : il dit quand, combien de temps, où et quoi. */
    public boolean aEteRendu() {
        return this == REALISE || this == PARTIELLEMENT_REALISE;
    }

    /** Entièrement réalisé : rien à justifier, aucun écart de réalisation. */
    public boolean estEntierementRealise() {
        return this == REALISE;
    }

    /** Clé du paramètre de module qui dit si cette nature exige une justification. */
    public String parametre() {
        return parametre;
    }

    /** Tant que l'établissement n'en a pas décidé, tout service qui n'est pas entièrement réalisé se justifie. */
    public boolean exigeUneJustificationParDefaut() {
        return !estEntierementRealise();
    }
}
