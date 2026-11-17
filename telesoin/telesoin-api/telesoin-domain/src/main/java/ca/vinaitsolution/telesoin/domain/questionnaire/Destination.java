package ca.vinaitsolution.telesoin.domain.questionnaire;

/**
 * À qui un formulaire publié est destiné (DYN-07).
 *
 * <p>Le même moteur — questions typées, conditions d'affichage, version publiée immuable — sert
 * deux usages qu'il ne faut pas confondre : ce que l'usager remplit lui-même dans son espace, et ce
 * que l'intervenant remplit à son sujet (évaluation, grille, note structurée). Une évaluation
 * clinique présentée à l'usager comme une tâche du jour serait une fuite de jugement clinique; un
 * questionnaire de l'usager rempli par l'intervenant masquerait qui a répondu.
 */
public enum Destination {
    USAGER,
    INTERVENANT
}
