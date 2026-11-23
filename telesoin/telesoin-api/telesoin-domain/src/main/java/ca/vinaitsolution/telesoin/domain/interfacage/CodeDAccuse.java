package ca.vinaitsolution.telesoin.domain.interfacage;

/**
 * Le code d'un accusé HL7 v2 (MSA-1, mode d'accusé original) : accepté, erreur à corriger par l'émetteur, ou rejet
 * qu'il peut réémettre tel quel.
 */
public enum CodeDAccuse {
    /** Reçu, consigné et traité. */
    AA,
    /** Reçu et consigné, mais son contenu est en défaut : l'émetteur corrige; une reprise reste possible ici. */
    AE,
    /** Refusé sans être pris en charge (illisible, version, source non autorisée) : rien n'est traité. */
    AR
}
