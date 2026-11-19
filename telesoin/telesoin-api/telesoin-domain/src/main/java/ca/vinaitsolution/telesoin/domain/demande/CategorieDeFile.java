package ca.vinaitsolution.telesoin.domain.demande;

/**
 * Les vues de la file de travail des demandes (critère 2.1 du Devis), chacune une règle que le code
 * calcule ({@link DemandeDeService#relevDe}) — aucune n'est saisie. Les catégories se recoupent : une
 * demande nouvelle et urgente compte dans les deux. Seules les demandes ouvertes y paraissent.
 */
public enum CategorieDeFile {
    /** Toutes les demandes ouvertes. */
    OUVERTES,
    /** Dans un état de nature « nouvelle » : reçues, pas encore prises en charge. */
    NOUVELLES,
    /** Dont la priorité porte l'attribut « urgente ». */
    URGENTES,
    /** Dont des éléments manquants sont notés. */
    INCOMPLETES,
    /** Confiées à un intervenant nommé. */
    ASSIGNEES,
    /** Dans un état de nature « en attente » (suspendues). */
    EN_ATTENTE,
    /** Dont l'échéance de traitement est passée. */
    ECHUES
}
