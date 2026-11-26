package ca.vinaitsolution.telesoin.domain.questionnaire;

/**
 * Types de question offerts au pilote clinique (section 10.3 de l'avis).
 *
 * <p>Volontairement restreint : cinq types couvrent les questionnaires de télésurveillance courants,
 * et chaque type supplémentaire est un type de plus à valider, à traduire, à rendre accessible et à
 * exporter. L'ajout d'un type doit rester une décision explicite.
 *
 * <p>Trois types ont été ajoutés par le lot A3 (critère 4.3 du Devis, ADR-0032) : la date, le choix
 * multiple et la valeur calculée. Ils ne servent que les formulaires de l'intervenant : l'application
 * mobile de l'usager ne sait rendre que les cinq premiers ({@link #estRenduParLeMobile()}), et le
 * serveur refuse de publier pour l'usager un formulaire qu'elle ne saurait pas afficher.
 */
public enum TypeQuestion {
    OUI_NON("Oui ou non"),
    ECHELLE("Échelle graduée"),
    CHOIX_UNIQUE("Choix unique"),
    NUMERIQUE("Valeur numérique"),
    TEXTE("Texte libre"),
    DATE("Date"),
    CHOIX_MULTIPLE("Choix multiple"),
    /** Valeur déduite des autres réponses par une expression : elle ne se saisit pas. */
    CALCUL("Valeur calculée");

    private final String libelle;

    TypeQuestion(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }

    public boolean exigeDesChoix() {
        return this == CHOIX_UNIQUE || this == ECHELLE || this == CHOIX_MULTIPLE;
    }

    /** L'application mobile de l'usager sait-elle rendre ce type ? Seuls les cinq types d'origine. */
    public boolean estRenduParLeMobile() {
        return this != DATE && this != CHOIX_MULTIPLE && this != CALCUL;
    }

    /**
     * L'application de l'intervenant sait-elle saisir ce type hors ligne (critère 6.8, ADR-0129) ? Tous, sauf la
     * valeur calculée : la calculer sur l'appareil exigerait d'y recopier le langage d'expressions.
     */
    public boolean seSaisitHorsLigne() {
        return this != CALCUL;
    }
}
