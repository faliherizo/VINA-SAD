package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Pourquoi une représentation a pris fin (US-646, ADR-0263). Une énumération, non un référentiel : chaque motif est
 * posé par le code qui met fin, jamais choisi par une personne.
 */
public enum MotifDeFinDeRepresentation {

    /** L'équipe a mis fin à la représentation : jugement levé, mandat révoqué, erreur de désignation. */
    RETRAIT_PAR_L_EQUIPE,

    /** L'échéance de revue est passée sans revue, et l'établissement retire alors l'accès (DYN-05). */
    ECHEANCE_DE_REVUE_DEPASSEE,

    /**
     * L'usager a atteint le seuil d'âge, la qualité tient à la minorité, et l'établissement ne maintient pas l'accès du
     * parent au-delà (DYN-05; Q-638b).
     */
    SEUIL_D_AGE_ATTEINT
}
