package ca.vinaitsolution.telesoin.domain.identite;

/** Comment une liaison préparée a cessé d'attendre (ADR-0261). Une liaison close ne se rouvre pas. */
public enum IssueDeLiaisonPreparee {

    /** La personne s'est connectée : la liaison institutionnelle réelle est inscrite. */
    CONSOMMEE,

    /** L'administration l'a retirée avant toute connexion. */
    REVOQUEE,

    /** Échue sans connexion, et close quand l'administration en a préparé une autre pour le même compte. */
    ECHUE
}
