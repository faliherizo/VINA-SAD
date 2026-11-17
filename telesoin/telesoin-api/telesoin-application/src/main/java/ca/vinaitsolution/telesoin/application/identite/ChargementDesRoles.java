package ca.vinaitsolution.telesoin.application.identite;

import ca.vinaitsolution.telesoin.domain.identite.DepotRolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.ModeleDeRole;
import ca.vinaitsolution.telesoin.domain.identite.RoleDEtablissement;
import ca.vinaitsolution.telesoin.domain.identite.RolesDEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Charge les rôles d'un établissement, semés des modèles à la première lecture (DYN-04).
 *
 * <p>Semer à la lecture : un établissement inscrit avant cette version reçoit ses rôles de départ
 * sans migration. Un rôle ne se supprimant jamais, un établissement sans rôle n'a jamais été semé.
 */
public class ChargementDesRoles {

    private final List<ModeleDeRole> modeles;
    private final DepotRolesDEtablissement depot;
    private final Supplier<UUID> identifiants;

    public ChargementDesRoles(List<ModeleDeRole> modeles, DepotRolesDEtablissement depot,
                              Supplier<UUID> identifiants) {
        this.modeles = List.copyOf(modeles);
        this.depot = depot;
        this.identifiants = identifiants;
    }

    public RolesDEtablissement charger(IdentifiantEtablissement etablissement) {
        List<RoleDEtablissement> roles = depot.roles(etablissement);
        if (!roles.isEmpty()) {
            return RolesDEtablissement.de(etablissement, roles);
        }
        RolesDEtablissement semes = RolesDEtablissement.semer(etablissement, modeles, identifiants);
        depot.enregistrer(semes);
        return semes;
    }

    public void enregistrer(RolesDEtablissement roles) {
        depot.enregistrer(roles);
    }

    public UUID nouvelIdentifiant() {
        return identifiants.get();
    }
}
