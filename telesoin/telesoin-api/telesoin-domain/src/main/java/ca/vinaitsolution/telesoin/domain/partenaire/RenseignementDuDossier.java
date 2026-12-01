package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Les catégories de renseignements du dossier que le portail peut montrer au partenaire (critère 8.3, principe du
 * minimum nécessaire, ADR-0141). Le service demandé et le fait du mandat restent toujours lisibles : sans eux, le
 * partenaire ne saurait ni à quoi il s'engage ni sous quelle entente. Tout le reste ne paraît que si le type de
 * prestataire l'ouvre, et seulement tant que l'usager admet le partage (ADR-0028).
 */
public enum RenseignementDuDossier {

    /** Le nom de l'usager. */
    NOM_DE_L_USAGER,

    /** L'objet de la demande de services. */
    OBJET_DE_LA_DEMANDE,

    /** Le motif de l'orientation vers le partenaire. */
    MOTIF_DE_L_ORIENTATION,

    /** L'échéance de la demande. */
    ECHEANCE,

    /**
     * Les éléments d'un plan partagé que portent d'autres que le partenaire (addenda 1, Q18; ADR-0178). Sans lui, le
     * partenaire ne lit que les éléments dont il est l'un des responsables, quelle que soit la portée de l'accès.
     */
    PLAN_COMPLET
}
