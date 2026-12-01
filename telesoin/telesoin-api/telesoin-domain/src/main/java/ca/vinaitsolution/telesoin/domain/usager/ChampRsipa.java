package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Les renseignements qu'un import du RSIPA sait lire (addenda 1, Q13; critères 4.4 et 3.2; ADR-0177). Chacun se lit
 * d'une colonne que le format de l'établissement nomme. Un usager s'apparie par son NAM ou par l'identifiant que le
 * RSIPA lui donne, jamais par son nom : le nom ne sert qu'à signaler une discordance.
 */
public enum ChampRsipa {
    /** Numéro d'assurance maladie de l'usager. */
    NAM(false),
    /** Identifiant de l'usager dans le système source du format (par défaut, le RSIPA). */
    IDENTIFIANT_SOURCE(false),
    /** Nom de famille, lu pour signaler une discordance avec la fiche, jamais pour apparier. */
    NOM(false),
    /** Jour de l'évaluation OEMC. */
    DATE_EVALUATION(true),
    /** Profil ISO-SMAF, de 1 à 14, calculé par le RSIPA. */
    PROFIL_ISO_SMAF(true),
    /** Score total d'incapacités du SMAF, de 0 à -87, calculé par le RSIPA. */
    SCORE_SMAF(false),
    /** Nature de l'évaluation (initiale, réévaluation…), en clair. */
    TYPE_EVALUATION(false),
    /** Numéro de l'évaluation dans le RSIPA. */
    NUMERO_EVALUATION(false),
    /** Sommaire de l'évaluation OEMC, en clair. */
    SOMMAIRE_OEMC(false);

    private final boolean obligatoire;

    ChampRsipa(boolean obligatoire) {
        this.obligatoire = obligatoire;
    }

    /** Vrai si le format doit nommer sa colonne. */
    public boolean estObligatoire() {
        return obligatoire;
    }
}
