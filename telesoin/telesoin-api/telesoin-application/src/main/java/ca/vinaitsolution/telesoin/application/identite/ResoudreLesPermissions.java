package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.IdentifiantRole;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.EnumSet;
import java.util.Set;

/**
 * Résout, à chaque requête, les permissions d'une identité authentifiée (ADR-0007) : celles de ses
 * rôles de départ et de ses rôles personnalisés, dans son établissement.
 *
 * <p>Le super-administrateur n'a aucun rôle d'établissement : ses permissions ne sont pas résolues,
 * et les fonctions de l'exploitation continuent de décider par son rôle codé, hors catalogue.
 */
public class ResoudreLesPermissions {

    private final ChargementDesRoles roles;
    private final DepotAttributionsDeRoles attributions;

    public ResoudreLesPermissions(ChargementDesRoles roles, DepotAttributionsDeRoles attributions) {
        this.roles = roles;
        this.attributions = attributions;
    }

    public ContexteAutorisation resoudre(ContexteAutorisation contexte) {
        if (contexte.roles().equals(EnumSet.of(Role.ROLE_TS_SUPER_ADMIN))) {
            return contexte;
        }
        RolesDEtablissement duLieu = roles.charger(contexte.etablissement());
        Set<IdentifiantRole> attribues = attributions.rolesDe(contexte.etablissement(),
                contexte.identifiantUtilisateur());
        return contexte.avecPermissions(duLieu.permissionsDe(contexte.roles(), attribues))
                .avecPortee(duLieu.permissionsDEquipe(contexte.roles(), attribues));
    }
}
