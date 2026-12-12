package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une occurrence d'intervention lue par le relevé des horaires (critère 17.6, Liquibase 086 et 090; ADR-0229,
 * ADR-0230) : seulement les colonnes que le relevé publie. En lecture seule — l'écriture des occurrences reste à leur
 * dépôt (ADR-0040) —, d'où {@link Immutable}.
 */
@Entity
@Immutable
@Table(name = "occurrence_intervention")
public class OccurrenceAuReleveJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "intervention_id", nullable = false)
    private UUID interventionId;

    @Column(name = "etablissement", nullable = false, length = 32)
    private String etablissement;

    @Column(name = "equipe_id", nullable = false)
    private UUID equipeId;

    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "jour", nullable = false)
    private LocalDate jour;

    @Column(name = "debut", nullable = false)
    private Instant debut;

    @Column(name = "fin", nullable = false)
    private Instant fin;

    @Column(name = "deplacee", nullable = false)
    private boolean deplacee;

    @Column(name = "annulee_a")
    private Instant annuleeA;

    @Column(name = "suspension_id")
    private UUID suspensionId;

    public UUID getIdentifiant() { return identifiant; }
    public UUID getInterventionId() { return interventionId; }
    public UUID getEquipeId() { return equipeId; }
    public UUID getUsagerId() { return usagerId; }
    public LocalDate getJour() { return jour; }
    public Instant getDebut() { return debut; }
    public Instant getFin() { return fin; }
    public boolean isDeplacee() { return deplacee; }
    public boolean isAnnulee() { return annuleeA != null; }
    public boolean isSuspendue() { return suspensionId != null; }
}
