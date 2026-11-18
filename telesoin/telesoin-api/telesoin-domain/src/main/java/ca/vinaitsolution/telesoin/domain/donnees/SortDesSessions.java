package ca.vinaitsolution.telesoin.domain.donnees;

/**
 * Ce qu'il est advenu, à l'exécution d'une destruction, des sessions ouvertes par les comptes effacés
 * (FONC-S06, FONC-S07; annexe 10.23.06 A).
 *
 * <p>Inscrit au journal d'effacement, et non déduit de la version de la plateforme qui relit le
 * journal : une destruction exécutée avant que la plateforme ne refuse ces sessions a laissé des
 * sessions utilisables jusqu'à leur expiration, et l'attestation retéléchargée plus tard doit encore
 * le dire.
 */
public enum SortDesSessions {

    /**
     * Destruction exécutée avant le contrôle du compte à chaque requête : les sessions déjà ouvertes
     * n'ont pas été fermées par le traitement.
     */
    NON_TRAITEES("NON fermées par ce traitement : une session ouverte avant l'exécution a pu rester "
            + "utilisable jusqu'à son expiration."),

    /**
     * Après l'effacement, et dans la même transaction, aucun compte visé n'était plus trouvé : chaque
     * requête relisant son compte en base, la suivante de chaque session ouverte est refusée.
     */
    REFUSEES("refusées dès leur requête suivante, sur toute instance de l'application : chaque requête "
            + "relit son compte en base, et la session est alors invalidée. Vérifié dans la transaction de "
            + "l'effacement : aucun compte visé ne subsiste.");

    private final String constat;

    SortDesSessions(String constat) {
        this.constat = constat;
    }

    /** Ce que l'attestation en dit, tel quel. */
    public String constat() {
        return constat;
    }
}
