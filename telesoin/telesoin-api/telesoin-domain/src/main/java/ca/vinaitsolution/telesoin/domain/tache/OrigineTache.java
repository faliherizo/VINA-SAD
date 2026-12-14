package ca.vinaitsolution.telesoin.domain.tache;

/**
 * D'où vient la tâche : de quelqu'un, ou d'un fait observé par la plateforme.
 *
 * <p>Reste une énumération, non un référentiel (FONC-T03) : c'est une provenance que pose le code
 * qui fait naître la tâche, jamais une valeur qu'une personne choisit. Une origine ajoutée par
 * l'établissement ne serait posée par rien, et le décompte des tâches retenues d'une synthèse
 * (AD-30) exige que chaque origine soit celle du code qui l'a produite.
 */
public enum OrigineTache {
    MANUELLE("Créée par un intervenant"),
    ALERTE("Dérivée d'une alerte"),
    ADHESION("Dérivée d'un défaut de transmission"),
    PARC("Dérivée d'un appareil à récupérer ou en défaut"),
    QUESTIONNAIRE("Dérivée d'une réponse à un questionnaire"),
    /*
     * Retenue d'une synthèse d'aide à l'interprétation — décision AD-30.
     *
     * Origine distincte, et c'est ce qui rend la fonction évaluable : dans six mois, la question
     * « l'aide a-t-elle changé quelque chose ? » se répond en comptant les tâches de cette origine
     * et en regardant ce qu'elles sont devenues. Les fondre dans MANUELLE rendrait la réponse
     * impossible à établir autrement que par impression.
     */
    INTERPRETATION("Retenue d'une synthèse d'aide à l'interprétation"),
    /*
     * Saisie faite hors ligne en conflit à la synchronisation (critère 6.9, ADR-0050) : quelqu'un a confirmé
     * le service depuis le téléchargement, ou une règle s'y oppose. La saisie n'écrase rien; la tâche dit à
     * l'équipe qu'il faut la réconcilier.
     */
    SYNCHRONISATION("Saisie hors ligne à réconcilier"),
    /*
     * Suite d'un suivi infirmier de la médication (addenda 1, Q40; ADR-0176) : un écart d'adhésion, un effet ou une
     * réaction observés appellent un suivi que l'équipe porte. Le fait déclencheur est l'observation.
     */
    MEDICATION("Dérivée du suivi de la médication"),
    /*
     * Avis de la représentation de l'usager (US-646, ADR-0263) : une revue de représentation qui approche ou dont
     * l'échéance est passée, un usager qui atteint le seuil d'âge du compte. L'équipe décide; rien ne bascule seul.
     */
    REPRESENTATION("Dérivée de la représentation de l'usager");

    private final String libelle;

    OrigineTache(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
