package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Les fonctions du portail partenaire qu'un type de prestataire peut ouvrir (critère 8.3, ADR-0141). La liste est
 * celle des gestes que le logiciel offre; quelles fonctions ouvrir à quel type est le choix de l'établissement,
 * jamais du code. Un type qui n'en ouvre aucune n'a pas de portail.
 */
public enum FonctionDuPortail {

    /** Recevoir des orientations, les accepter ou les refuser et les commenter (critère 2.4). */
    ORIENTATIONS,

    /** Écrire à l'établissement sur un mandat en cours (critère 8.4). */
    MESSAGES,

    /** Signaler un écart ou un événement nécessitant un suivi (critère 8.5). */
    SIGNALEMENTS,

    /** Confirmer les visites planifiées par l'établissement sous mandat (critère 8.5). */
    CONFIRMATION_DES_SERVICES,

    /** Déclarer un service rendu hors plan (critère 8.5, ADR-0081). */
    SERVICES_DECLARES,

    /** Déclarer ses disponibilités (critère 8.4, ADR-0077). */
    DISPONIBILITES,

    /** Lire et télécharger les pièces que l'équipe lui ouvre (critère 8.2, ADR-0080). */
    PIECES_PARTAGEES,

    /** Déposer des pièces en quarantaine (critère 8.4, ADR-0089). */
    DEPOT_DE_PIECES,

    /**
     * Lire, en lecture seule, les plans auxquels l'établissement l'a nommé et dont il lui a ouvert l'accès (addenda 1,
     * Q18; ADR-0178).
     */
    PLANS_PARTAGES
}
