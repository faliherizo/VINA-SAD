package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.PermissionsDesIntervenants;
import java.util.Set;

/**
 * Les permissions qu'un autre compte tient de ses rôles connus de la plateforme (critère 5.3, ADR-0040) :
 * les rôles de départ de son compte local, et les rôles personnalisés qui lui sont attribués dans
 * l'établissement — la même résolution que {@code ResoudreLesPermissions}, sans la personne.
 *
 * <p>Un compte fédéré n'a pas de compte local : ses rôles de départ ne sont connus qu'à sa connexion, et
 * seuls ses rôles personnalisés comptent ici.
 */
public class PermissionsConnuesDesComptes implements PermissionsDesIntervenants {

    private final ChargementDesRoles roles;
    private final DepotAttributionsDeRoles attributions;
    private final DepotComptes comptes;

    public PermissionsConnuesDesComptes(ChargementDesRoles roles, DepotAttributionsDeRoles attributions,
                                        DepotComptes comptes) {
        this.roles = roles;
        this.attributions = attributions;
        this.comptes = comptes;
    }

    @Override
    public boolean detient(ContexteAutorisation contexte, String intervenant, String permission) {
        Set<Role> deDepart = comptes.deLEtablissement(contexte, contexte.etablissement()).stream()
                .filter(compte -> compte.identifiant().equalsIgnoreCase(intervenant))
                .findFirst().map(CompteUtilisateur::roles).orElse(Set.of());
        return detient(contexte, intervenant, deDepart, permission);
    }

    /** La même résolution pour un compte déjà lu : qui parcourt les comptes ne les relit pas un à un. */
    public boolean detient(ContexteAutorisation contexte, CompteUtilisateur compte, String permission) {
        return detient(contexte, compte.identifiant(), compte.roles(), permission);
    }

    private boolean detient(ContexteAutorisation contexte, String intervenant, Set<Role> deDepart, String permission) {
        return roles.charger(contexte.etablissement())
                .permissionsDe(deDepart, attributions.rolesDe(contexte.etablissement(), intervenant))
                .contains(permission);
    }
}
