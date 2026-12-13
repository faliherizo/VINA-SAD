package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Ce qu'un avis apprend au titulaire d'un compte, à sa prochaine connexion (US-647, ADR-0244). Aucun ne porte de
 * renseignement clinique ni ne nomme l'autre dossier : l'écran en dit l'effet sur l'accès, en langue simple.
 */
public enum NatureDAvisAuCompte {

    /** Le dossier de ce compte a été versé dans un autre : la session ouvre désormais le dossier conservé. */
    DOSSIER_REGROUPE,

    /** Un autre compte de la même personne, ouvert au dossier versé, est suspendu : celui-ci demeure. */
    AUTRE_COMPTE_SUSPENDU,

    /** La fusion a été annulée : chaque dossier redevient distinct, et le compte retrouve le sien. */
    FUSION_ANNULEE
}
