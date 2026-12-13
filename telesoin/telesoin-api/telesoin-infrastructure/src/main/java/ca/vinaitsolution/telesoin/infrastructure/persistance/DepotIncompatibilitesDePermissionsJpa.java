package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DepotIncompatibilitesDePermissions;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Incompatibilités de permissions d'un établissement (critère 18.8; ADR-0082, Liquibase 123; ADR-0229). Une règle levée
 * reçoit sa levée et reste inscrite : aucune ligne ne s'efface.
 */
@Repository
public class DepotIncompatibilitesDePermissionsJpa implements DepotIncompatibilitesDePermissions {

    private final IncompatibilitesDePermissionsRepository incompatibilites;

    public DepotIncompatibilitesDePermissionsJpa(IncompatibilitesDePermissionsRepository incompatibilites) {
        this.incompatibilites = incompatibilites;
    }

    @Override
    @Transactional(readOnly = true)
    public List<IncompatibiliteDePermissions> enVigueur(IdentifiantEtablissement etablissement) {
        return incompatibilites.findByEtablissementAndLeveeLeIsNullOrderByPremiereAscSecondeAsc(etablissement.code())
                .stream().map(IncompatibiliteDePermissionsJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public void declarer(IncompatibiliteDePermissions regle) {
        incompatibilites.save(IncompatibiliteDePermissionsJpa.de(regle));
    }

    @Override
    @Transactional
    public void lever(IdentifiantEtablissement etablissement, UUID identifiant, SignatureDeVersion levee) {
        incompatibilites.lever(etablissement.code(), identifiant, levee.par(), levee.le());
    }
}
