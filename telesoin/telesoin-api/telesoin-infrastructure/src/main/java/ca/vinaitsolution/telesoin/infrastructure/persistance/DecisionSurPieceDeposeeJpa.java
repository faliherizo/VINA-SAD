package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire.Decision;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La décision sur une pièce déposée par un partenaire (critère 8.4; ADR-0089, Liquibase 129), en ajout seul : une par
 * pièce — sa clé primaire est celle de la pièce, qui refuse une seconde décision.
 */
@Entity
@Immutable
@Table(name = "decision_piece_deposee")
public class DecisionSurPieceDeposeeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "depot_id")
    private UUID depot;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "acceptee", nullable = false)
    private boolean acceptee;

    @Column(name = "motif", length = 500)
    private String motif;

    @Column(name = "categorie_id")
    private UUID categorie;

    @Column(name = "piece_id")
    private UUID piece;

    @Column(name = "decide_par", length = 128, nullable = false)
    private String decidePar;

    @Column(name = "decide_le", nullable = false)
    private Instant decideLe;

    protected DecisionSurPieceDeposeeJpa() {
    }

    static DecisionSurPieceDeposeeJpa de(PieceDeposeeParLePartenaire decide) {
        Decision decision = decide.decision().orElseThrow();
        DecisionSurPieceDeposeeJpa ligne = new DecisionSurPieceDeposeeJpa();
        ligne.depot = decide.identifiant();
        ligne.etablissement = decide.etablissement().code();
        ligne.usager = decide.usager().valeur();
        ligne.acceptee = decision.acceptee();
        ligne.motif = decision.motif();
        ligne.categorie = decision.categorie();
        ligne.piece = decision.piece();
        ligne.decidePar = decision.par();
        ligne.decideLe = decision.le();
        return ligne;
    }

    Decision versDomaine() {
        return new Decision(acceptee, motif, categorie, piece, decidePar, decideLe);
    }

    @Override
    public UUID getId() {
        return depot;
    }
}
