package ca.vinaitsolution.telesoin.domain.tournee;

/**
 * Ce qu'il est advenu d'une saisie de terrain reçue par le serveur (critère 6.9 du Devis, ADR-0050).
 * Énumération technique : l'appareil s'en sert pour décider s'il efface sa copie.
 */
public enum IssueDeLOperation {

    /** Rejouée par son cas d'utilisation : elle vaut désormais au dossier. */
    APPLIQUEE,
    /**
     * Non appliquée parce que l'état a changé depuis le téléchargement ou qu'une règle métier s'y oppose : la
     * saisie est conservée au serveur et une tâche de réconciliation est ouverte. Rien n'est écrasé.
     */
    EN_CONFLIT,
    /** Refusée faute de droit ou d'objet (occurrence inconnue, hors de portée) : rien n'est conservé. */
    REFUSEE
}
