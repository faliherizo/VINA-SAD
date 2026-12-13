package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne.Revocation;
import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne.Trace;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La révocation d'un client de l'API d'échange externe (ADR-0096, Liquibase 137), en ajout seul : une par client, la
 * première fait foi. Elle ne s'écrit que par {@link RevocationsDeClientsExternesRepository#revoquer}.
 */
@Entity
@Immutable
@Table(name = "revocation_client_externe")
public class RevocationDeClientExterneJpa {

    @Id
    @Column(name = "client_id")
    private UUID client;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "revoque_par", length = 128, nullable = false)
    private String revoquePar;

    @Column(name = "revoque_le", nullable = false)
    private Instant revoqueLe;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    protected RevocationDeClientExterneJpa() {
    }

    Revocation versDomaine() {
        return new Revocation(new Trace(revoquePar, revoqueLe), motif);
    }
}
