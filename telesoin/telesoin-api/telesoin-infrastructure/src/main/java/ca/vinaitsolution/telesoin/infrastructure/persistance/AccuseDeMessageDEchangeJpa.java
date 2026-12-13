package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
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
import org.hibernate.annotations.Immutable;

/**
 * L'accusé de réception ou de lecture d'un message d'échange par un compte (ADR-0182, Liquibase 224), en ajout seul :
 * un de chaque sorte par compte et par message, le premier fait foi. Il ne s'écrit que par
 * {@link AccusesDeMessagesRepository#accuser}.
 */
@Entity
@Immutable
@Table(name = "accuse_de_message_d_echange")
@IdClass(AccuseDeMessageDEchangeJpa.Cle.class)
public class AccuseDeMessageDEchangeJpa {

    @Id
    @Column(name = "message_id")
    private UUID message;

    @Id
    @Column(name = "compte", length = 128)
    private String compte;

    @Id
    @Column(name = "lu")
    private boolean lu;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "fil_id", nullable = false)
    private UUID fil;

    @Column(name = "accuse_le", nullable = false)
    private Instant accuseLe;

    protected AccuseDeMessageDEchangeJpa() {
    }

    DepotEchanges.Accuse versDomaine() {
        return new DepotEchanges.Accuse(new IdentifiantEtablissement(etablissement), fil, message, compte, lu, accuseLe);
    }

    /** Clé composite : le message, le compte, et la sorte d'accusé (lu ou reçu). */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID message;
        private String compte;
        private boolean lu;

        public Cle() {
        }

        public Cle(UUID message, String compte, boolean lu) {
            this.message = message;
            this.compte = compte;
            this.lu = lu;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(message, cle.message)
                    && Objects.equals(compte, cle.compte) && lu == cle.lu;
        }

        @Override
        public int hashCode() {
            return Objects.hash(message, compte, lu);
        }
    }
}
