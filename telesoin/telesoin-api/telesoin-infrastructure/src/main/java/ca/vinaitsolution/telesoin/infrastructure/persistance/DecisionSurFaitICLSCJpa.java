package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSCPropose;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La décision de l'équipe sur un fait reçu d'I-CLSC (critère 19.8, ADR-0112, Liquibase 151), en ajout seul : une par
 * fait, la base refuse la seconde.
 */
@Entity
@Immutable
@Table(name = "decision_sur_fait_iclsc")
public class DecisionSurFaitICLSCJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "fait_id")
    private UUID fait;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "issue", length = 16, nullable = false)
    private String issue;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected DecisionSurFaitICLSCJpa() {
    }

    static DecisionSurFaitICLSCJpa de(FaitICLSCPropose decide) {
        FaitICLSCPropose.Decision decision = decide.decision().orElseThrow();
        DecisionSurFaitICLSCJpa ligne = new DecisionSurFaitICLSCJpa();
        ligne.fait = decide.identifiant();
        ligne.etablissement = decide.etablissement().code();
        ligne.usager = decide.usager().valeur();
        ligne.issue = decision.issue().name();
        ligne.motif = decision.motif();
        ligne.par = decision.par();
        ligne.le = decision.le();
        return ligne;
    }

    FaitICLSCPropose.Decision versDomaine() {
        return new FaitICLSCPropose.Decision(FaitICLSCPropose.Issue.valueOf(issue), motif, par, le);
    }

    @Override
    public UUID getId() {
        return fait;
    }
}
