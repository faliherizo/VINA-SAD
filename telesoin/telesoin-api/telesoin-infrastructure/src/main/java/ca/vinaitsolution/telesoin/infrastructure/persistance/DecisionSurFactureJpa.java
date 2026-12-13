package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.FactureDePrestataire;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La décision sur une facture de prestataire (critère 9.1; ADR-0067, Liquibase 111), en ajout seul : une par facture —
 * sa clé primaire est celle de la facture, qui refuse une seconde décision.
 */
@Entity
@Immutable
@Table(name = "decision_sur_facture")
public class DecisionSurFactureJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "facture_id")
    private UUID facture;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Enumerated(EnumType.STRING)
    @Column(name = "issue", length = 12, nullable = false)
    private FactureDePrestataire.Issue issue;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected DecisionSurFactureJpa() {
    }

    static DecisionSurFactureJpa de(FactureDePrestataire decidee) {
        FactureDePrestataire.Decision decision = decidee.decision().orElseThrow();
        DecisionSurFactureJpa ligne = new DecisionSurFactureJpa();
        ligne.facture = decidee.identifiant();
        ligne.etablissement = decidee.etablissement().code();
        ligne.issue = decision.issue();
        ligne.motif = decision.motif();
        ligne.par = decision.par();
        ligne.le = decision.le();
        return ligne;
    }

    FactureDePrestataire.Decision versDomaine() {
        return new FactureDePrestataire.Decision(issue, motif, par, le);
    }

    @Override
    public UUID getId() {
        return facture;
    }
}
