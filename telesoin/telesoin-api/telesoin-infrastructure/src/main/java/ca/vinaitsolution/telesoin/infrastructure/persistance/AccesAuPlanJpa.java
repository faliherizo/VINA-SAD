package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.InscriptionAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import ca.vinaitsolution.telesoin.domain.partenaire.PorteeDeLaLecture;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un accès en lecture seule au plan d'un usager, accordé à un partenaire nommé (addenda 1, Q18; ADR-0178, Liquibase
 * 222), en ajout seul : son retrait s'inscrit à part ({@link RetraitDAccesAuPlanJpa}). Sa ligne sert de verrou à ce
 * retrait.
 */
@Entity
@Immutable
@Table(name = "acces_partenaire_au_plan")
public class AccesAuPlanJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "nomination_id", nullable = false)
    private UUID nomination;

    @Column(name = "plan_id", nullable = false)
    private UUID plan;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "partenaire_id", nullable = false)
    private UUID partenaire;

    @Enumerated(EnumType.STRING)
    @Column(name = "portee", length = 32, nullable = false)
    private PorteeDeLaLecture portee;

    @Column(name = "jusqu_au", nullable = false)
    private LocalDate jusquAu;

    @Column(name = "accorde_par", length = 128, nullable = false)
    private String accordePar;

    @Column(name = "accorde_le", nullable = false)
    private Instant accordeLe;

    protected AccesAuPlanJpa() {
    }

    static AccesAuPlanJpa de(AccesAuPlan acces) {
        AccesAuPlanJpa ligne = new AccesAuPlanJpa();
        ligne.identifiant = acces.identifiant();
        ligne.etablissement = acces.etablissement().code();
        ligne.nomination = acces.nomination();
        ligne.plan = acces.vise().plan();
        ligne.usager = acces.vise().usager().valeur();
        ligne.partenaire = acces.partenaire();
        ligne.portee = acces.lecture().portee();
        ligne.jusquAu = acces.lecture().jusquAu();
        ligne.accordePar = acces.accord().par();
        ligne.accordeLe = acces.accord().le();
        return ligne;
    }

    /** L'accès relu, avec son retrait s'il en a un. */
    AccesAuPlan versDomaine(RetraitDAccesAuPlanJpa retrait) {
        return new AccesAuPlan(identifiant, new IdentifiantEtablissement(etablissement), nomination,
                new PlanVise(plan, new IdentifiantUsager(usager)), partenaire, new AccesAuPlan.Lecture(portee, jusquAu),
                new InscriptionAuPlan(accordePar, accordeLe),
                Optional.ofNullable(retrait).map(RetraitAuPlanEnBase::versDomaine));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
