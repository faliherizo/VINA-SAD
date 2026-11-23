package ca.vinaitsolution.telesoin.domain.interfacage;

/**
 * Codes d'erreur d'un accusé HL7 v2 (table HL7 0357), portés au segment ERR (critère 19.6, ADR-0063) : ils disent à
 * l'émetteur quoi corriger, sans exposer de détail interne.
 */
public enum CodeDErreurHl7 {
    SEQUENCE_DE_SEGMENTS("100", "Segment sequence error"),
    CHAMP_REQUIS_ABSENT("101", "Required field missing"),
    TYPE_DE_DONNEE("102", "Data type error"),
    TYPE_DE_MESSAGE_NON_PRIS_EN_CHARGE("200", "Unsupported message type"),
    VERSION_NON_PRISE_EN_CHARGE("203", "Unsupported version id"),
    IDENTIFIANT_INCONNU("204", "Unknown key identifier"),
    ERREUR_INTERNE("207", "Application internal error");

    private final String code;
    private final String libelle;

    CodeDErreurHl7(String code, String libelle) {
        this.code = code;
        this.libelle = libelle;
    }

    public String code() {
        return code;
    }

    /** Le libellé de la table 0357, tel que l'émetteur le reconnaît. */
    public String libelle() {
        return libelle;
    }
}
