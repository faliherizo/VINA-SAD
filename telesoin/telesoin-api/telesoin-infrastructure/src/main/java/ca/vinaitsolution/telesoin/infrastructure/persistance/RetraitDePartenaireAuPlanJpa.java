package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le retrait d'un partenaire nommé au plan (addenda 1, Q18; ADR-0178, Liquibase 222), en ajout seul, une fois : sa clé primaire est celle de ce qui
 * est retiré.
 */
@Entity
@Immutable
@Table(name = "retrait_partenaire_au_plan")
public class RetraitDePartenaireAuPlanJpa extends RetraitAuPlanEnBase {

    @Id
    @Column(name = "nomination_id")
    private UUID nomination;

    protected RetraitDePartenaireAuPlanJpa() {
    }

    static RetraitDePartenaireAuPlanJpa de(PartenaireAuPlan retiree) {
        RetraitDePartenaireAuPlanJpa ligne = new RetraitDePartenaireAuPlanJpa();
        ligne.nomination = retiree.identifiant();
        ligne.remplir(retiree.etablissement(), retiree.vise(), retiree.retrait().orElseThrow());
        return ligne;
    }

    @Override
    public UUID getId() {
        return nomination;
    }
}
