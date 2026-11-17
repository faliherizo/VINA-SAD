package ca.vinaitsolution.telesoin.domain.tache;

/** D'où vient la tâche : de quelqu'un, ou d'un fait observé par la plateforme. */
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
    INTERPRETATION("Retenue d'une synthèse d'aide à l'interprétation");

    private final String libelle;

    OrigineTache(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
