package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * L'en-tête d'un plan d'intervention (critères 4.2 et 4.11, Liquibase 077; ADR-0030), en ajout seul : un plan ne
 * change que par ses versions ({@link VersionDuPlanJpa}). Les modules qui le citent sans le lire (critères 5.2 et
 * 7.4; ADR-0040, ADR-0043) n'en consultent que l'établissement, l'usager et la demande.
 */
@Entity
@Immutable
@Table(name = "plan_intervention")
public class PlanDInterventionJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "type_valeur_id", nullable = false)
    private UUID typeValeurId;

    @Column(name = "titre", length = 200, nullable = false)
    private String titre;

    @Column(name = "demande_service_id")
    private UUID demandeServiceId;

    protected PlanDInterventionJpa() {
    }

    static PlanDInterventionJpa de(PlanDIntervention plan) {
        PlanDIntervention.Designation designation = plan.entete().designation();
        PlanDInterventionJpa ligne = new PlanDInterventionJpa();
        ligne.identifiant = plan.identifiant();
        ligne.etablissement = plan.etablissement().code();
        ligne.usagerId = plan.usager().valeur();
        ligne.typeValeurId = designation.type().valeur();
        ligne.titre = designation.titre();
        ligne.demandeServiceId = designation.demandeDeService().orElse(null);
        return ligne;
    }

    PlanDIntervention.EnteteDuPlan entete() {
        return new PlanDIntervention.EnteteDuPlan(identifiant, new IdentifiantEtablissement(etablissement),
                new IdentifiantUsager(usagerId), new PlanDIntervention.Designation(new IdentifiantValeur(typeValeurId),
                titre, Optional.ofNullable(demandeServiceId)));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
