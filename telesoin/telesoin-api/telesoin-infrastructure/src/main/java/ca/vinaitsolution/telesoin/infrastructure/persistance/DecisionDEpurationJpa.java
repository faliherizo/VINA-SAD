package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.DecisionDEpuration;
import ca.vinaitsolution.telesoin.domain.conservation.PropositionDEpuration;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** La décision sur une proposition d'épuration (Liquibase 082; ADR-0036), en ajout seul : une seule par proposition. */
@Entity
@Immutable
@Table(name = "decision_d_epuration")
public class DecisionDEpurationJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "proposition")
    private UUID proposition;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "approuvee", nullable = false)
    private boolean approuvee;

    @Column(name = "decidee_par", length = 128, nullable = false)
    private String decideePar;

    @Column(name = "decidee_a", nullable = false)
    private Instant decideeA;

    @Column(name = "motif", length = 1000)
    private String motif;

    protected DecisionDEpurationJpa() {
    }

    static DecisionDEpurationJpa de(PropositionDEpuration decidee, DecisionDEpuration decision) {
        DecisionDEpurationJpa ligne = new DecisionDEpurationJpa();
        ligne.proposition = decidee.consignation().identifiant();
        ligne.etablissement = decidee.consignation().etablissement().code();
        ligne.approuvee = decision.approuvee();
        ligne.decideePar = decision.par();
        ligne.decideeA = decision.a();
        ligne.motif = decision.motif().orElse(null);
        return ligne;
    }

    DecisionDEpuration versDomaine() {
        return new DecisionDEpuration(approuvee, decideePar, decideeA, Optional.ofNullable(motif));
    }

    @Override
    public UUID getId() {
        return proposition;
    }
}
