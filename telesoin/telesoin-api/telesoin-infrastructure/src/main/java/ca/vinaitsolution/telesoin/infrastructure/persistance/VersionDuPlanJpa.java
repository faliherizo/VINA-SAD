package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EntreeDeRegistre;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.ReferenceDeGabarit;
import ca.vinaitsolution.telesoin.domain.plan.RegistresDeLaVersion;
import ca.vinaitsolution.telesoin.domain.plan.VersionDuPlan;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version d'un plan d'intervention (critères 4.2 et 4.11, Liquibase 077, 194 et 197; ADR-0030, ADR-0142), en ajout
 * seul. La base n'admet qu'une version par numéro et par plan; ses éléments, leurs responsables et ses inscriptions
 * en registre sont rangés à part, sous son identifiant.
 */
@Entity
@Immutable
@Table(name = "plan_intervention_version")
public class VersionDuPlanJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "numero", nullable = false)
    private int numero;

    @Column(name = "en_vigueur_le", nullable = false)
    private LocalDate enVigueurLe;

    @Column(name = "auteur", length = 128, nullable = false)
    private String auteur;

    @Column(name = "enregistree_a", nullable = false)
    private Instant enregistreeA;

    @Column(name = "motif", length = 500)
    private String motif;

    @Column(name = "gabarit_code", length = 64)
    private String gabaritCode;

    @Column(name = "gabarit_version")
    private Integer gabaritVersion;

    protected VersionDuPlanJpa() {
    }

    static VersionDuPlanJpa de(UUID identifiant, PlanDIntervention plan, VersionDuPlan version) {
        VersionDuPlanJpa ligne = new VersionDuPlanJpa();
        ligne.identifiant = identifiant;
        ligne.planId = plan.identifiant();
        ligne.etablissement = plan.etablissement().code();
        ligne.usagerId = plan.usager().valeur();
        ligne.numero = version.numero();
        ligne.enVigueurLe = version.enVigueurLe();
        ligne.auteur = version.auteur();
        ligne.enregistreeA = version.enregistreeA();
        ligne.motif = version.motif().orElse(null);
        ligne.gabaritCode = version.registres().gabarit().map(ReferenceDeGabarit::code).orElse(null);
        ligne.gabaritVersion = version.registres().gabarit().map(ReferenceDeGabarit::version).orElse(null);
        return ligne;
    }

    UUID planId() {
        return planId;
    }

    VersionDuPlan versDomaine(List<ElementDuPlan> elements, List<EntreeDeRegistre> inscriptions) {
        Optional<ReferenceDeGabarit> gabarit = Optional.ofNullable(gabaritCode)
                .map(code -> new ReferenceDeGabarit(code, gabaritVersion));
        return new VersionDuPlan(numero, new VersionDuPlan.Enregistrement(enVigueurLe, auteur, enregistreeA),
                Optional.ofNullable(motif), elements, new RegistresDeLaVersion(gabarit, inscriptions));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
