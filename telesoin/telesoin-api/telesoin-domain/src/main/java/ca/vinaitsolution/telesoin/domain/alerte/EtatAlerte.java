package ca.vinaitsolution.telesoin.domain.alerte;

import java.util.Set;

/**
 * Cycle de vie d'une alerte. Chaque transition est horodatée et attribuée (section 17.1 de l'avis :
 * génération, consultation, prise en charge, fermeture, escalade).
 */
public enum EtatAlerte {
    GENEREE,
    CONSULTEE,
    PRISE_EN_CHARGE,
    ESCALADEE,
    FERMEE;

    /** Transitions permises. Toute autre transition est refusée par l'agrégat. */
    public boolean peutAllerVers(EtatAlerte cible) {
        return switch (this) {
            case GENEREE -> Set.of(CONSULTEE, PRISE_EN_CHARGE, ESCALADEE, FERMEE).contains(cible);
            case CONSULTEE -> Set.of(PRISE_EN_CHARGE, ESCALADEE, FERMEE).contains(cible);
            case PRISE_EN_CHARGE -> Set.of(ESCALADEE, FERMEE).contains(cible);
            case ESCALADEE -> Set.of(PRISE_EN_CHARGE, FERMEE).contains(cible);
            case FERMEE -> false;
        };
    }

    public boolean estTerminal() {
        return this == FERMEE;
    }
}
