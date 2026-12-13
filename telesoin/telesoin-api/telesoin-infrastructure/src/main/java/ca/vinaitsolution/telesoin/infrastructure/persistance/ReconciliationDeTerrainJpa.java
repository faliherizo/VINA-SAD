package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.tournee.DecisionDeReconciliation;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La décision sur une saisie de terrain en conflit (critère 6.9; ADR-0084, Liquibase 125), en ajout seul : une par
 * saisie — sa clé primaire est celle de la saisie, ce qui départage deux décisions simultanées.
 */
@Entity
@Immutable
@Table(name = "reconciliation_de_terrain")
public class ReconciliationDeTerrainJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "operation_id")
    private UUID operation;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Enumerated(EnumType.STRING)
    @Column(name = "sens", length = 16, nullable = false)
    private DecisionDeReconciliation.Sens sens;

    @Column(name = "version_du_service")
    private Integer versionDuService;

    @Column(name = "motif", length = 1000)
    private String motif;

    @Column(name = "decide_par", length = 128, nullable = false)
    private String decidePar;

    @Column(name = "decide_le", nullable = false)
    private Instant decideLe;

    protected ReconciliationDeTerrainJpa() {
    }

    static ReconciliationDeTerrainJpa de(DecisionDeReconciliation decision) {
        ReconciliationDeTerrainJpa ligne = new ReconciliationDeTerrainJpa();
        ligne.operation = decision.reception();
        ligne.etablissement = decision.etablissement().code();
        ligne.usager = decision.usager().valeur();
        ligne.sens = decision.sens();
        ligne.versionDuService = decision.versionDuService().orElse(null);
        ligne.motif = decision.motif().orElse(null);
        ligne.decidePar = decision.decidePar();
        ligne.decideLe = decision.decideeA();
        return ligne;
    }

    DecisionDeReconciliation versDomaine() {
        return new DecisionDeReconciliation(operation, new IdentifiantEtablissement(etablissement),
                new IdentifiantUsager(usager), sens, Optional.ofNullable(versionDuService), Optional.ofNullable(motif),
                decidePar, decideLe);
    }

    @Override
    public UUID getId() {
        return operation;
    }
}
