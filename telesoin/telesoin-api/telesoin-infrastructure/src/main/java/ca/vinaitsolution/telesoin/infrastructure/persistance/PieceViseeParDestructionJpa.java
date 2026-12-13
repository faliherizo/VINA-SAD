package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une pièce jointe nommée par une instruction de destruction (Liquibase 131; ADR-0091), en ajout seul : la base n'ouvre
 * les verrous d'une pièce jointe qu'à l'instruction qui la nomme ici.
 */
@Entity
@Immutable
@Table(name = "piece_visee_par_destruction")
@IdClass(PieceViseeParDestructionJpa.Cle.class)
public class PieceViseeParDestructionJpa extends EntiteAIdentifiantAttribue<PieceViseeParDestructionJpa.Cle> {

    /** Clé composite : l'instruction et la pièce visée. */
    public record Cle(UUID instruction, UUID piece) implements Serializable {
    }

    @Id
    @Column(name = "instruction")
    private UUID instruction;

    @Id
    @Column(name = "piece_id")
    private UUID piece;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager", nullable = false)
    private UUID usager;

    protected PieceViseeParDestructionJpa() {
    }

    static PieceViseeParDestructionJpa de(UUID instruction, UUID piece, String etablissement, UUID usager) {
        PieceViseeParDestructionJpa ligne = new PieceViseeParDestructionJpa();
        ligne.instruction = instruction;
        ligne.piece = piece;
        ligne.etablissement = etablissement;
        ligne.usager = usager;
        return ligne;
    }

    UUID piece() {
        return piece;
    }

    @Override
    public Cle getId() {
        return new Cle(instruction, piece);
    }
}
