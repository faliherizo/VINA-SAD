package ca.vinaitsolution.telesoin.domain.facturation;

/** Ce qui sépare les décimales d'un nombre facturé (critère 9.1, ADR-0110). */
public enum SeparateurDecimal {
    POINT,
    VIRGULE,
    POINT_OU_VIRGULE;

    boolean admet(char signe) {
        return signe == '.' && this != VIRGULE || signe == ',' && this != POINT;
    }
}
