package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.ConflitDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DecisionDeReconciliation;
import ca.vinaitsolution.telesoin.domain.tournee.DepotConflitsDeTerrain;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA des saisies de terrain en conflit et de leurs décisions (critère 6.9, ADR-0084, Liquibase 125;
 * ADR-0229). La saisie se lit au journal des opérations (094); la décision s'inscrit à côté, une fois — la clé primaire
 * de la base le garantit même entre deux décisions simultanées : la seconde devient un refus métier —, et ne s'y
 * modifie jamais.
 */
@Repository
public class DepotConflitsDeTerrainJpa implements DepotConflitsDeTerrain {

    private final ReconciliationsDeTerrainRepository reconciliations;

    public DepotConflitsDeTerrainJpa(ReconciliationsDeTerrainRepository reconciliations) {
        this.reconciliations = reconciliations;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ConflitDeTerrain> deLaTache(IdentifiantEtablissement etablissement, UUID tache) {
        return reconciliations.deLaTache(etablissement.code(), tache, Limit.of(1)).stream().findFirst()
                .map(lu -> new ConflitDeTerrain(lu.saisie().versDomaine(),
                        Optional.ofNullable(lu.decision()).map(ReconciliationDeTerrainJpa::versDomaine)));
    }

    @Override
    @Transactional
    public void decider(DecisionDeReconciliation decision) {
        try {
            reconciliations.saveAndFlush(ReconciliationDeTerrainJpa.de(decision));
        } catch (DataIntegrityViolationException refus) {
            if (!ViolationDUnicite.est(refus)) {
                throw refus;
            }
            throw new RegleMetierViolee("refus.infrastructure.persistance.saisie-vient-etre-appliquee-ecartee-quelqu-autre",
                    "Cette saisie vient d'être appliquée ou écartée par quelqu'un d'autre : relisez-la.");
        }
    }
}
