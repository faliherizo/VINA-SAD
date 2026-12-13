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
 * Une statistique transmise à I-CLSC (critère 2.6, ADR-0064, ADR-0170, Liquibase 108, 206 et 245), en ajout seul :
 * chaque clé de fait appartient à un seul message de l'établissement, et la clé primaire le garantit.
 */
@Entity
@Immutable
@Table(name = "fait_de_lot_iclsc")
@IdClass(FaitDeLotICLSCJpa.Cle.class)
public class FaitDeLotICLSCJpa extends EntiteAIdentifiantAttribue<FaitDeLotICLSCJpa.Cle> {

    /** La clé d'une réservation : l'établissement et la clé du fait. */
    public record Cle(String etablissement, String cle) implements Serializable {
    }

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "cle", length = 80)
    private String cle;

    @Column(name = "lot", length = 64, nullable = false)
    private String lot;

    @Column(name = "message_id", nullable = false)
    private UUID message;

    protected FaitDeLotICLSCJpa() {
    }

    /** La réservation de ce fait au message qui le porte, nommé par son identifiant de contrôle. */
    static FaitDeLotICLSCJpa reserve(String etablissement, String cle, String controle, UUID message) {
        FaitDeLotICLSCJpa ligne = new FaitDeLotICLSCJpa();
        ligne.etablissement = etablissement;
        ligne.cle = cle;
        ligne.lot = controle;
        ligne.message = message;
        return ligne;
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, cle);
    }
}
