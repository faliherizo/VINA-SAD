package ca.vinaitsolution.telesoin.domain.cles;

/**
 * Les étapes du cycle de vie d'une clé maîtresse que le registre consigne (Devis 16.10, ADR-0060), et celles du sel
 * de pseudonymisation qu'elle enveloppe (ADR-0101).
 */
public enum NatureDEvenementDeCle {
    GENEREE("Générée"),
    PIVOTEE("Pivotée"),
    DETRUITE("Détruite"),
    /** Première version du sel de pseudonymisation, enveloppée par la clé maîtresse (ADR-0101). */
    SEL_GENERE("Sel de pseudonymisation généré"),
    /** Nouvelle version du sel de pseudonymisation; les précédentes restent lisibles. */
    SEL_RENOUVELE("Sel de pseudonymisation renouvelé");

    private final String libelle;

    NatureDEvenementDeCle(String libelle) {
        this.libelle = libelle;
    }

    public String libelle() {
        return libelle;
    }
}
