package ca.vinaitsolution.telesoin.domain.servicerendu;

/**
 * Qui signe la confirmation d'un service (ADR-0103) : l'usager lui-même, ou la personne qui le représente ou
 * l'accompagne quand il ne peut signer. Énumération technique : le récapitulatif signé le dit en toutes lettres.
 */
public enum QualiteDuSignataire {

    USAGER("l'usager"),
    REPRESENTANT("son représentant");

    private final String enClair;

    QualiteDuSignataire(String enClair) {
        this.enClair = enClair;
    }

    public String enClair() {
        return enClair;
    }
}
