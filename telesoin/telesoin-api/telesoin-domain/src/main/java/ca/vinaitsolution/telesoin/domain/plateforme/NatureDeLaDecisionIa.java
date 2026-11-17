package ca.vinaitsolution.telesoin.domain.plateforme;

/** Ce que l'organisme peut décider d'une autorisation accordée (Contrat 10.26.03). */
public enum NatureDeLaDecisionIa {
    /** Restreindre l'usage, ou l'assortir de conditions : l'autorisation demeure. */
    RESTRICTION,
    /** Retirer l'autorisation : l'usage cesse à la date d'effet. */
    RETRAIT
}
