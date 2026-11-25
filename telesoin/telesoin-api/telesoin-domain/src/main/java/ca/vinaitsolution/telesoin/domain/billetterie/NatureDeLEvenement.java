package ca.vinaitsolution.telesoin.domain.billetterie;

/** Ce qui arrive à une demande de soutien; chaque fait s'ajoute à son historique, qui ne s'efface pas (ADR-0105). */
public enum NatureDeLEvenement {
    OUVERTURE,
    QUALIFICATION,
    PRISE_EN_CHARGE,
    COMMENTAIRE,
    RESOLUTION,
    FERMETURE,
    REOUVERTURE,
    /** Une nouvelle occurrence de l'alerte d'origine est rattachée à la demande encore ouverte. */
    RATTACHEMENT_D_INCIDENT,
    /** La supervision annonce que l'alerte d'origine est rétablie. */
    RETABLISSEMENT_D_INCIDENT
}
