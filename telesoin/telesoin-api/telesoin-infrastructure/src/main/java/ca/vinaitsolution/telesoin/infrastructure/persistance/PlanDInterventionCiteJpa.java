package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Ce qu'un plan d'intervention (Liquibase 077) laisse lire aux modules qui le citent sans le lire (critères 5.2 et
 * 7.4; ADR-0040, ADR-0043) : son établissement, son usager et la demande dont il découle. Lecture seule : le plan
 * lui-même s'écrit par son propre adaptateur, que cette vue étroite ne remplace pas.
 */
@Entity
@Immutable
@Table(name = "plan_intervention")
public class PlanDInterventionCiteJpa {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "demande_service_id")
    private UUID demandeServiceId;

    protected PlanDInterventionCiteJpa() {
    }
}
