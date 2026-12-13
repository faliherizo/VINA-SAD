package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.piecejointe.PieceJointe;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Le retrait d'une pièce jointe (critère 3.7, ADR-0061, Liquibase 105), en ajout seul : un par pièce. */
@Entity
@Immutable
@Table(name = "piece_jointe_retrait")
public class RetraitDePieceJointeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "piece_id")
    private UUID pieceId;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "retiree_par", length = 128, nullable = false)
    private String retireePar;

    @Column(name = "retiree_le", nullable = false)
    private Instant retireeLe;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    protected RetraitDePieceJointeJpa() {
    }

    static RetraitDePieceJointeJpa de(PieceJointe piece, PieceJointe.Retrait retrait) {
        RetraitDePieceJointeJpa ligne = new RetraitDePieceJointeJpa();
        ligne.pieceId = piece.identifiant();
        ligne.etablissement = piece.etablissement().code();
        ligne.usagerId = piece.usager().valeur();
        ligne.retireePar = retrait.par();
        ligne.retireeLe = retrait.le().truncatedTo(ChronoUnit.MILLIS);
        ligne.motif = retrait.motif();
        return ligne;
    }

    PieceJointe.Retrait versDomaine() {
        return new PieceJointe.Retrait(retireePar, retireeLe, motif);
    }

    @Override
    public UUID getId() {
        return pieceId;
    }
}
