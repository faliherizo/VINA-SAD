package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le retrait d'un partage de pièce (critère 8.4; ADR-0080, Liquibase 121), en ajout seul : un par partage — sa clé
 * primaire est celle du partage, qui refuse un second retrait.
 */
@Entity
@Immutable
@Table(name = "retrait_partage_piece")
public class RetraitDePartageDePieceJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "partage_id")
    private UUID partage;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "retire_par", length = 128, nullable = false)
    private String retirePar;

    @Column(name = "retire_le", nullable = false)
    private Instant retireLe;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    protected RetraitDePartageDePieceJpa() {
    }

    static RetraitDePartageDePieceJpa de(PartageDePiece retire) {
        PartageDePiece.Retrait retrait = retire.retrait().orElseThrow();
        RetraitDePartageDePieceJpa ligne = new RetraitDePartageDePieceJpa();
        ligne.partage = retire.identifiant();
        ligne.etablissement = retire.etablissement().code();
        ligne.usager = retire.usager().valeur();
        ligne.retirePar = retrait.par();
        ligne.retireLe = retrait.le();
        ligne.motif = retrait.motif();
        return ligne;
    }

    PartageDePiece.Retrait versDomaine() {
        return new PartageDePiece.Retrait(retirePar, retireLe, motif);
    }

    @Override
    public UUID getId() {
        return partage;
    }
}
