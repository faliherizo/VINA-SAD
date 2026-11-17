package ca.vinaitsolution.telesoin.domain.questionnaire;

/**
 * Types de question offerts au pilote clinique (section 10.3 de l'avis).
 *
 * <p>Volontairement restreint : cinq types couvrent les questionnaires de télésurveillance courants,
 * et chaque type supplémentaire est un type de plus à valider, à traduire, à rendre accessible et à
 * exporter. L'ajout d'un type doit rester une décision explicite.
 */
public enum TypeQuestion {
    OUI_NON("Oui ou non"),
    ECHELLE("Échelle graduée"),
    CHOIX_UNIQUE("Choix unique"),
    NUMERIQUE("Valeur numérique"),
    TEXTE("Texte libre");

    private final String libelle;

    TypeQuestion(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    public boolean exigeDesChoix() {
        return this == CHOIX_UNIQUE || this == ECHELLE;
    }
}
