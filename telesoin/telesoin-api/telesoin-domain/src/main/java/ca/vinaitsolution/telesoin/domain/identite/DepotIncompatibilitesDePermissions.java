package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.List;
import java.util.UUID;

/**
 * Port des incompatibilités de permissions d'un établissement (critère 18.8, ADR-0082).
 *
 * <p>Une règle ne s'efface pas : levée, elle cesse de s'appliquer mais reste lisible avec qui l'a levée
 * et quand. {@link #enVigueur} ne rend que les règles non levées.
 */
public interface DepotIncompatibilitesDePermissions {

    List<IncompatibiliteDePermissions> enVigueur(IdentifiantEtablissement etablissement);

    void declarer(IncompatibiliteDePermissions regle);

    void lever(IdentifiantEtablissement etablissement, UUID identifiant, SignatureDeVersion levee);
}
