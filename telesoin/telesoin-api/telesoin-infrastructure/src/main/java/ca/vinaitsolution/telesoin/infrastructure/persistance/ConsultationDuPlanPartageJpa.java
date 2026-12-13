package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.ConsultationDuPlanPartage;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une lecture d'un plan partagé depuis le portail partenaire (addenda 1, Q18; ADR-0178, Liquibase 222), en ajout seul. */
@Entity
@Immutable
@Table(name = "consultation_plan_partenaire")
public class ConsultationDuPlanPartageJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "acces_id", nullable = false)
    private UUID acces;

    @Column(name = "plan_id", nullable = false)
    private UUID plan;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "compte", length = 128, nullable = false)
    private String compte;

    @Column(name = "consulte_le", nullable = false)
    private Instant consulteLe;

    @Column(name = "version", nullable = false)
    private int version;

    protected ConsultationDuPlanPartageJpa() {
    }

    static ConsultationDuPlanPartageJpa de(ConsultationDuPlanPartage consultation) {
        ConsultationDuPlanPartageJpa ligne = new ConsultationDuPlanPartageJpa();
        ligne.identifiant = consultation.identifiant();
        ligne.etablissement = consultation.etablissement().code();
        ligne.acces = consultation.acces();
        ligne.plan = consultation.vise().plan();
        ligne.usager = consultation.vise().usager().valeur();
        ligne.compte = consultation.compte();
        ligne.consulteLe = consultation.le();
        ligne.version = consultation.version();
        return ligne;
    }

    ConsultationDuPlanPartage versDomaine() {
        return new ConsultationDuPlanPartage(identifiant, new IdentifiantEtablissement(etablissement), acces,
                new PlanVise(plan, new IdentifiantUsager(usager)), compte, consulteLe, version);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
