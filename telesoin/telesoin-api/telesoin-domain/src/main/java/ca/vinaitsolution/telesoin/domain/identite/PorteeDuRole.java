package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Portée d'un rôle d'établissement (FONC-T01, ADR-0007) : sur quoi ses permissions s'exercent.
 *
 * <p>Seules les portées que les données fondent aujourd'hui sont offertes. L'équipe l'est : une
 * alerte porte l'équipe responsable du suivi, et l'organisation sait qui en est membre. Le
 * territoire ne l'est pas encore — aucun usager ni épisode ne porte de territoire, et l'inventer
 * reviendrait à refuser ou accorder au hasard.
 */
public enum PorteeDuRole {

    /** Tout l'établissement : la portée des rôles de départ, inchangée. */
    ETABLISSEMENT,

    /** Les seules données dont l'équipe responsable compte la personne parmi ses membres. */
    EQUIPE
}
