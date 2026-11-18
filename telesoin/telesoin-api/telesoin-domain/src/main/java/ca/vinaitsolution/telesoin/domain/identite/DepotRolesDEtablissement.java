package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.List;

/**
 * Port des rôles d'établissement et de leurs versions publiées (DYN-04, FONC-T05).
 *
 * <p>{@link #enregistrer} insère ou met à jour, ne retire rien, et publie dans la même écriture une
 * {@link VersionDeRole} signée pour chaque rôle que sa dernière version ne décrit plus.
 */
public interface DepotRolesDEtablissement {

    List<RoleDEtablissement> roles(IdentifiantEtablissement etablissement);

    void enregistrer(RolesDEtablissement roles, SignatureDeVersion signature);

    /** Les versions publiées d'un rôle, de la première à la dernière. */
    List<VersionDeRole> versions(IdentifiantEtablissement etablissement, IdentifiantRole role);
}
