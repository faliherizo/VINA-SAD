package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un intervenant assigné à une occurrence, lu par le relevé des horaires (critère 17.6, Liquibase 086; ADR-0229,
 * ADR-0231). La table est en ajout seul : un intervenant remplacé y reste, et c'est son retrait qui l'écarte
 * ({@link RetraitAuReleveJpa}).
 */
@Entity
@Immutable
@Table(name = "participant_occurrence")
public class ParticipantAuReleveJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrenceId;

    @Column(name = "etablissement", nullable = false, length = 32)
    private String etablissement;

    @Column(name = "intervenant", nullable = false, length = 128)
    private String intervenant;

    @Column(name = "assigne_a", nullable = false)
    private Instant assigneA;

    public UUID getOccurrenceId() { return occurrenceId; }
    public String getIntervenant() { return intervenant; }
}
