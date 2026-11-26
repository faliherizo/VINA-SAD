package ca.vinaitsolution.telesoin.domain.demarrage;

/** Ce que devient le suivi demandé par une ligne de démarrage (critère 19.13, ADR-0128). */
public enum IssueDuSuivi {

    /** La ligne ne demande aucun suivi, ou n'écrit rien. */
    AUCUN,
    /** Un épisode de suivi s'ouvre, avec son protocole, sa version et son équipe responsable. */
    OUVERTURE,
    /** Le même suivi (protocole, version, équipe) est déjà ouvert : rejouer le fichier n'en ouvre pas un second. */
    DEJA_OUVERT
}
