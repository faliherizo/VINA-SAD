package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/** Port des rôles d'établissement; {@link #enregistrer} insère ou met à jour, ne retire rien. */
public interface DepotRolesDEtablissement {

    List<RoleDEtablissement> roles(IdentifiantEtablissement etablissement);

    void enregistrer(RolesDEtablissement roles);
}
