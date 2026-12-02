package ca.vinaitsolution.telesoin.domain.communication.echanges;

/**
 * Le rôle d'une personne dans un groupe transverse (ADR-0182) : le modérateur tient la liste des membres, ouvre le
 * groupe à un partenaire et retire un message; le membre lit et écrit.
 */
public enum RoleDansLeFil {
    MEMBRE,
    MODERATEUR
}
