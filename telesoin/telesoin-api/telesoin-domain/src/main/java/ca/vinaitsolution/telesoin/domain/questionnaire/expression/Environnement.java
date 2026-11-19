package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

/**
 * Ce qu'une évaluation lit du monde : la valeur d'un code de question, et la date du jour.
 *
 * <p>Rien d'autre. La date est fournie, jamais lue à l'horloge, pour que l'évaluation reste une
 * fonction pure de ses entrées — c'est elle que les cas partagés rejouent au serveur et au
 * navigateur.
 */
public interface Environnement {

    /** Valeur retenue pour ce code, ou {@link Valeur#NUL} s'il n'en a pas. */
    Valeur valeurDe(String code);

    /** Date du jour, en jours depuis le 1970-01-01. */
    long aujourdhui();
}
