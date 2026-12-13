package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Emetteur;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA du journal des saisies de terrain (critère 6.9, ADR-0050, Liquibase 094; ADR-0229). Une saisie s'y
 * inscrit une fois par intervenant et par identifiant client — la contrainte d'unicité de la base refuse la seconde,
 * même simultanée —, et ne s'y modifie jamais.
 */
@Repository
public class DepotOperationsDeTerrainJpa implements DepotOperationsDeTerrain {

    private final OperationsDeTerrainRepository operations;

    public DepotOperationsDeTerrainJpa(OperationsDeTerrainRepository operations) {
        this.operations = operations;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OperationRecue> recue(Emetteur emetteur, UUID identifiantClient) {
        return operations.findByEtablissementAndIntervenantAndIdentifiantClient(emetteur.etablissement().code(),
                emetteur.intervenant(), identifiantClient).map(OperationDeTerrainJpa::versDomaine);
    }

    @Override
    @Transactional
    public void consigner(OperationRecue recue) {
        operations.saveAndFlush(OperationDeTerrainJpa.de(recue));
    }
}
