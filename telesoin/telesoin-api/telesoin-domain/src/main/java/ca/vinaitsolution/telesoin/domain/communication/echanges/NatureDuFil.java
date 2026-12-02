package ca.vinaitsolution.telesoin.domain.communication.echanges;

/**
 * Ce qu'est un fil d'échanges entre intervenants (addenda 1, Q35; ADR-0182). Chaque nature a sa règle de composition,
 * lue par le code : le groupe d'une équipe suit l'organisation, le groupe transverse ses modérateurs, le fil à deux
 * ses deux personnes. Ce n'est pas une liste de l'établissement.
 */
public enum NatureDuFil {

    /** Le groupe d'une équipe de l'organisation : ses membres sont ceux de l'équipe, sans double saisie. */
    EQUIPE,
    /** Un groupe formé par un responsable (comité, garde, projet), tenu par ses modérateurs. */
    TRANSVERSE,
    /** Deux comptes de l'établissement, un seul fil actif entre eux. */
    A_DEUX
}
