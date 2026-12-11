package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le jour où une version d'un plan d'intervention entre en vigueur (Liquibase 077), seul ce qu'en lit le « service
 * autorisé » (critère 7.4, ADR-0043). Lecture seule : les versions s'écrivent par l'adaptateur des plans.
 */
@Entity
@Immutable
@Table(name = "plan_intervention_version")
public class EntreeEnVigueurDePlanJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Column(name = "en_vigueur_le", nullable = false)
    private LocalDate enVigueurLe;

    protected EntreeEnVigueurDePlanJpa() {
    }
}
