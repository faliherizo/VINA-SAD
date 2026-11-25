package ca.vinaitsolution.telesoin.domain.servicerendu;

/**
 * Ce qui reste de la position de l'intervenant à la confirmation (ADR-0103) : un constat, jamais les coordonnées.
 * Énumération technique : chaque valeur est décidée par le calcul ou par l'appareil, l'établissement n'y ajoute rien.
 */
public enum ConstatDePosition {

    /** À la tolérance de l'établissement, ou plus près, du lieu de la prestation. */
    DANS_LA_ZONE,
    /** Plus loin que la tolérance. */
    HORS_DE_LA_ZONE,
    /** L'intervenant a refusé, à son appareil, de partager sa position. */
    PERMISSION_REFUSEE,
    /** L'appareil n'a pas pu situer l'intervenant (pas de signal, délai dépassé). */
    POSITION_INDISPONIBLE,
    /** La position est trop imprécise pour trancher : son incertitude dépasse la tolérance. */
    PRECISION_INSUFFISANTE,
    /** Le lieu de la prestation n'a pas pu être localisé : rien à quoi comparer. */
    LIEU_NON_LOCALISE;

    /** Vrai si le constat repose sur une distance mesurée. */
    public boolean estMesure() {
        return this == DANS_LA_ZONE || this == HORS_DE_LA_ZONE;
    }

    /** Vrai si l'appareil peut le déclarer de lui-même, faute de position. */
    public boolean estDeLAppareil() {
        return this == PERMISSION_REFUSEE || this == POSITION_INDISPONIBLE;
    }
}
