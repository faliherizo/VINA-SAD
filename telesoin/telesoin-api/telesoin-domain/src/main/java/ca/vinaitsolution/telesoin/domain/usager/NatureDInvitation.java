package ca.vinaitsolution.telesoin.domain.usager;

/**
 * À qui s'adresse une invitation au portail (US-642, ADR-0244) : l'usager lui-même, ou un proche aidant qui aura son
 * propre compte, lié au dossier par le consentement de l'usager. Chacune a sa règle d'émission.
 */
public enum NatureDInvitation {
    /** Le compte de l'usager : une seule invitation active par fiche, sous la finalité « portail » accordée. */
    USAGER,
    /** Le compte d'un proche aidant : autant que l'usager en désigne, chacun avec sa portée. */
    PROCHE
}
