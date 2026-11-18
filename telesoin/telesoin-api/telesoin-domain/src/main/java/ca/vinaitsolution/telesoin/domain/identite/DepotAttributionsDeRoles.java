package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.List;
import java.util.Set;

/**
 * Port des rôles personnalisés attribués aux comptes d'un établissement.
 *
 * <p>Toute attribution ou tout retrait effectif inscrit, dans la même écriture, un
 * {@link MouvementDAttribution} signé (FONC-T05); un geste sans effet n'inscrit rien.
 */
public interface DepotAttributionsDeRoles {

    Set<IdentifiantRole> rolesDe(IdentifiantEtablissement etablissement, String compte);

    Set<String> comptesAyant(IdentifiantEtablissement etablissement, IdentifiantRole role);

    void attribuer(IdentifiantEtablissement etablissement, String compte, IdentifiantRole role,
                   SignatureDeVersion signature);

    void retirer(IdentifiantEtablissement etablissement, String compte, IdentifiantRole role,
                 SignatureDeVersion signature);

    /** Les mouvements d'un rôle, du plus ancien au plus récent. */
    List<MouvementDAttribution> mouvements(IdentifiantEtablissement etablissement, IdentifiantRole role);
}
