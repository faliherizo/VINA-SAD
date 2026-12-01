package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Ce qu'un accès en lecture seule ouvre d'un plan au partenaire nommé (addenda 1, Q18; ADR-0178). L'équipe choisit
 * la portée à l'accord; la portée la plus large n'est permise que si les règles du type du partenaire montrent le
 * plan complet ({@link RenseignementDuDossier#PLAN_COMPLET}) — c'est la règle de l'établissement, non celle du code.
 */
public enum PorteeDeLaLecture {

    /** Les éléments de la version en vigueur dont le partenaire est l'un des responsables : le minimum nécessaire. */
    ELEMENTS_QUI_LE_CONCERNENT,

    /** Tous les éléments de la version en vigueur, ceux que portent d'autres compris. */
    PLAN_COMPLET
}
