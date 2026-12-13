package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.RecuARelire;
import ca.vinaitsolution.telesoin.domain.notification.RecuAttendu;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Un reçu de livraison que la passerelle mobile laisse à relire (critère 6.5, ADR-0109, Liquibase 148). Il s'inscrit
 * avec la consignation de l'envoi accepté ({@link RecusARelireRepository#inscrire}); seul l'instant de sa relecture
 * s'écrit ensuite, une fois ({@link RecusARelireRepository#marquerRelu}).
 */
@Entity
@Table(name = "recu_a_relire")
@IdClass(RecuARelireJpa.Cle.class)
public class RecuARelireJpa {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "ticket", length = 100)
    private String ticket;

    @Column(name = "envoi_id", nullable = false, updatable = false)
    private UUID envoi;

    @Column(name = "jeton", length = 260, nullable = false, updatable = false)
    private String jeton;

    @Column(name = "accepte_le", nullable = false, updatable = false)
    private Instant accepteLe;

    @Column(name = "relu_le")
    private Instant reluLe;

    protected RecuARelireJpa() {
    }

    RecuARelire versDomaine() {
        return new RecuARelire(envoi, new IdentifiantEtablissement(etablissement), new RecuAttendu(ticket, jeton),
                accepteLe);
    }

    /** Clé composite : l'établissement et le ticket de la passerelle. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private String ticket;

        public Cle() {
        }

        public Cle(String etablissement, String ticket) {
            this.etablissement = etablissement;
            this.ticket = ticket;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(ticket, cle.ticket);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, ticket);
        }
    }
}
