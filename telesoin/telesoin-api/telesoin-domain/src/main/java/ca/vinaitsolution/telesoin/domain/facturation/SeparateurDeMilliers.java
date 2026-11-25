package ca.vinaitsolution.telesoin.domain.facturation;

/** Ce qui sépare les milliers d'un nombre facturé (critère 9.1, ADR-0110). */
public enum SeparateurDeMilliers {
    AUCUN(""),
    ESPACE("   "),
    VIRGULE(","),
    POINT("."),
    APOSTROPHE("'");

    private final String signes;

    SeparateurDeMilliers(String signes) {
        this.signes = signes;
    }

    boolean estUn(char signe) {
        return signes.indexOf(signe) >= 0;
    }

    /** Le même signe ne peut pas séparer à la fois les milliers et les décimales. */
    boolean seConfondAvec(SeparateurDecimal decimal) {
        return signes.length() == 1 && decimal.admet(signes.charAt(0));
    }
}
