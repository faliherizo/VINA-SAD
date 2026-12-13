package ca.vinaitsolution.telesoin.domain.identite;

/** Ce que l'administration a décidé d'un rôle proposé par un groupe du fournisseur (ADR-0249). */
public enum DecisionSurProposition {
    /** Le rôle a été attribué au compte, sous la séparation des tâches. */
    CONFIRMEE,
    /** Le rôle n'a pas été attribué. */
    REFUSEE
}
