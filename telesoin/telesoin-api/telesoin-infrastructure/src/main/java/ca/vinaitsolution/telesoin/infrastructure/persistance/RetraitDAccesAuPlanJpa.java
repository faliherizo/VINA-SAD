package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le retrait d'un accès d'un partenaire au plan (addenda 1, Q18; ADR-0178, Liquibase 222), en ajout seul, une fois : sa clé primaire est celle de ce qui
 * est retiré.
 */
@Entity
@Immutable
@Table(name = "retrait_acces_partenaire_au_plan")
public class RetraitDAccesAuPlanJpa extends RetraitAuPlanEnBase {

    @Id
    @Column(name = "acces_id")
    private UUID acces;

    protected RetraitDAccesAuPlanJpa() {
    }

    static RetraitDAccesAuPlanJpa de(AccesAuPlan retire) {
        RetraitDAccesAuPlanJpa ligne = new RetraitDAccesAuPlanJpa();
        ligne.acces = retire.identifiant();
        ligne.remplir(retire.etablissement(), retire.vise(), retire.retrait().orElseThrow());
        return ligne;
    }

    @Override
    public UUID getId() {
        return acces;
    }
}
