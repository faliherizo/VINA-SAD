package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.DepotIncompatibilitesDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.SeparationDesTaches;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;
import java.util.Set;

/**
 * Critère 18.8 (ADR-0082) — les rôles codés donnés à un compte à sa création ne réunissent aucune paire de
 * permissions que l'établissement a déclarée incompatible : leurs rôles de départ en portent les permissions.
 *
 * <p>Sans règle en vigueur, rien n'est lu de plus : la création d'un compte ne sème pas les rôles.
 */
public class CumulDesRolesDeDepart {

    private final ChargementDesRoles roles;
    private final DepotIncompatibilitesDePermissions incompatibilites;

    public CumulDesRolesDeDepart(ChargementDesRoles roles, DepotIncompatibilitesDePermissions incompatibilites) {
        this.roles = roles;
        this.incompatibilites = incompatibilites;
    }

    public void exigerCompatible(IdentifiantEtablissement etablissement, String compte, Set<Role> rolesCodes) {
        List<IncompatibiliteDePermissions> enVigueur = incompatibilites.enVigueur(etablissement);
        if (enVigueur.isEmpty()) {
            return;
        }
        SeparationDesTaches.de(enVigueur).exigerCumulCompatible(compte,
                roles.charger(etablissement).permissionsCumulees(rolesCodes, Set.of()));
    }
}
