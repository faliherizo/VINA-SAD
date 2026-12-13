package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import ca.vinaitsolution.telesoin.domain.partenaire.RetraitAuPlan;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import java.time.Instant;
import java.util.UUID;

/**
 * Ce que portent en commun le retrait d'une nomination et celui d'un accès au plan (ADR-0178, Liquibase 222) : qui,
 * quand, pourquoi, sous l'établissement et l'usager du plan. La clé primaire, propre à chaque table, est celle de ce
 * qui est retiré.
 */
@MappedSuperclass
public abstract class RetraitAuPlanEnBase extends EntiteAIdentifiantAttribue<UUID> {

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "retire_par", length = 128, nullable = false)
    private String retirePar;

    @Column(name = "retire_le", nullable = false)
    private Instant retireLe;

    @Column(name = "motif", length = 500, nullable = false)
    private String motif;

    protected RetraitAuPlanEnBase() {
    }

    /** Remplit les colonnes communes du retrait, sous l'établissement et l'usager du plan visé. */
    void remplir(IdentifiantEtablissement etablissement, PlanVise vise, RetraitAuPlan retrait) {
        this.etablissement = etablissement.code();
        this.usager = vise.usager().valeur();
        this.retirePar = retrait.par();
        this.retireLe = retrait.le();
        this.motif = retrait.motif();
    }

    RetraitAuPlan versDomaine() {
        return new RetraitAuPlan(retirePar, retireLe, motif);
    }
}
