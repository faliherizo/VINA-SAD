package ca.vinaitsolution.telesoin.domain.identite;

import java.util.UUID;

/** Identité d'un rôle d'établissement. */
public record IdentifiantRole(UUID valeur) {

    public IdentifiantRole {
        if (valeur == null) {
            throw new RoleInvalide("refus.domaine.identite.role-identifiant",
                    "Un rôle a un identifiant.");
        }
    }
}
