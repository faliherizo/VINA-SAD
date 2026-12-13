package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.Suppression;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La suppression d'un message d'échange, qui garde sa place dans le fil (ADR-0182, Liquibase 224), en ajout seul : une
 * par message, la première fait foi. Elle ne s'écrit que par {@link SuppressionsDeMessagesRepository#supprimer}.
 */
@Entity
@Immutable
@Table(name = "suppression_de_message_d_echange")
public class SuppressionDeMessageDEchangeJpa {

    @Id
    @Column(name = "message_id")
    private UUID message;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "supprime_par", length = 128, nullable = false)
    private String supprimePar;

    @Column(name = "supprime_le", nullable = false)
    private Instant supprimeLe;

    protected SuppressionDeMessageDEchangeJpa() {
    }

    Suppression versDomaine() {
        return new Suppression(supprimePar, supprimeLe);
    }
}
