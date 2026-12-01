package ca.vinaitsolution.telesoin.domain.sante;

/**
 * Ce que dit une administration consignée (addenda 1, Q40; ADR-0176) : prévue, donnée ou non donnée.
 *
 * <p>Une liste fermée, non une liste de l'établissement : chaque issue décide de ce que l'administration doit porter —
 * l'heure prévue, l'heure et la dose données, le motif de ce qui n'a pas été donné — et seule l'issue donnée ou non
 * donnée est un acte, soumis au champ d'exercice de l'intervenant.
 */
public enum IssueDAdministration {
    /** Une prise attendue, à une heure dite, non encore documentée. */
    PREVUE,
    /** Le médicament a été administré : la dose, la voie et l'heure le disent. */
    DONNEE,
    /** Le médicament n'a pas été administré : le motif le dit. */
    NON_DONNEE;

    /** Vrai pour l'issue qui consigne un geste — donnée ou non donnée —, non une prévision. */
    public boolean estUnActe() {
        return this != PREVUE;
    }
}
