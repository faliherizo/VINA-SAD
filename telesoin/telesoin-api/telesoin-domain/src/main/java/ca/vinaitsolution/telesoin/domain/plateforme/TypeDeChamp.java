package ca.vinaitsolution.telesoin.domain.plateforme;

/** Type d'un champ de configuration de module (DYN-SA-05). */
public enum TypeDeChamp {
    ENTIER,
    BOOLEEN,
    TEXTE,
    CHOIX,
    /** Fuseau horaire IANA d'une région (ex. America/Toronto) : il porte les changements d'heure. */
    FUSEAU
}
