package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Set;

/** Port des rôles personnalisés attribués aux comptes d'un établissement. */
public interface DepotAttributionsDeRoles {

    Set<IdentifiantRole> rolesDe(IdentifiantEtablissement etablissement, String compte);

    Set<String> comptesAyant(IdentifiantEtablissement etablissement, IdentifiantRole role);

    void attribuer(IdentifiantEtablissement etablissement, String compte, IdentifiantRole role);

    void retirer(IdentifiantEtablissement etablissement, String compte, IdentifiantRole role);
}
