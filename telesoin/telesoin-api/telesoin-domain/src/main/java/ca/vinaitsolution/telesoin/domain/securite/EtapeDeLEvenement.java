package ca.vinaitsolution.telesoin.domain.securite;

/** Où en est un événement, calculé de ce qui est inscrit — jamais saisi. */
public enum EtapeDeLEvenement {
    /** Ouvert, pas encore signalé à l'organisme : le délai « immédiat » court. */
    A_SIGNALER,
    /** Signalé; l'enquête et les mesures se poursuivent. */
    SIGNALE,
    /** Le rapport post-événement est produit (10.23.05 c). */
    RAPPORT_PRODUIT
}
