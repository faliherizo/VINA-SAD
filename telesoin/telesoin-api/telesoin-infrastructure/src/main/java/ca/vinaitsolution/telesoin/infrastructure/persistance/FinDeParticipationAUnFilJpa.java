package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * La fin d'une participation à un fil d'échanges (ADR-0182, Liquibase 224), en ajout seul : une par participation, la
 * première fait foi. Elle ne s'écrit que par {@link FinsDeParticipationRepository#clore}.
 */
@Entity
@Immutable
@Table(name = "fin_de_participation_a_un_fil")
public class FinDeParticipationAUnFilJpa {

    @Id
    @Column(name = "participation_id")
    private UUID participation;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "fil_id", nullable = false)
    private UUID fil;

    @Column(name = "jusqua", nullable = false)
    private Instant jusqua;

    protected FinDeParticipationAUnFilJpa() {
    }
}
