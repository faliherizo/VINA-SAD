package ca.vinaitsolution.telesoin.domain.demarrage;

/**
 * Ce que devient la personne d'une ligne de démarrage (critère 19.13, ADR-0128). En simulation, l'issue dit ce que
 * l'exécution ferait; à l'exécution, ce qu'elle a fait.
 */
public enum IssueDeLigne {

    /** Aucune fiche ne porte ce numéro : la fiche est créée. */
    NOUVEL_USAGER,
    /** La fiche existe et concorde (rapprochement IDENTIQUE) : rien n'est réécrit, et rien n'est doublé. */
    USAGER_EXISTANT,
    /**
     * La fiche existe et diffère (rapprochement DIVERGENT), ou un autre suivi est déjà ouvert : rien n'est écrit, la
     * décision revient à l'équipe, au registre ou au dossier.
     */
    A_TRANCHER,
    /** Le contrôle de qualité a refusé la ligne : rien n'est écrit, le motif est donné. */
    REFUSEE
}
