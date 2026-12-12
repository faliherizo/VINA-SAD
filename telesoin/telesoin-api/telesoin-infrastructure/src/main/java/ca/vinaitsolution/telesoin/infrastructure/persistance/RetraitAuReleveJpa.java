package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le retrait d'un intervenant remplacé sur une occurrence, lu par le relevé des horaires pour l'écarter des
 * affectations (critère 17.6, Liquibase 090; ADR-0044, ADR-0229, ADR-0230). En lecture seule.
 */
@Entity
@Immutable
@Table(name = "retrait_participant")
public class RetraitAuReleveJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrenceId;

    @Column(name = "etablissement", nullable = false, length = 32)
    private String etablissement;

    @Column(name = "intervenant", nullable = false, length = 128)
    private String intervenant;

    public UUID getOccurrenceId() { return occurrenceId; }
    public String getIntervenant() { return intervenant; }
}
