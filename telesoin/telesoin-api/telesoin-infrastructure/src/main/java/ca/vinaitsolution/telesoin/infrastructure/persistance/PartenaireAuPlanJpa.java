package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.InscriptionAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un partenaire nommé au plan d'un usager (addenda 1, Q18; ADR-0178, Liquibase 222), en ajout seul : son retrait
 * s'inscrit à part ({@link RetraitDePartenaireAuPlanJpa}). Sa ligne sert de verrou à ce retrait.
 */
@Entity
@Immutable
@Table(name = "partenaire_au_plan")
public class PartenaireAuPlanJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "plan_id", nullable = false)
    private UUID plan;

    @Column(name = "usager_id", nullable = false)
    private UUID usager;

    @Column(name = "partenaire_id", nullable = false)
    private UUID partenaire;

    @Column(name = "role", length = 300, nullable = false)
    private String role;

    @Column(name = "personne_ressource", length = 128)
    private String personneRessource;

    @Column(name = "nomme_par", length = 128, nullable = false)
    private String nommePar;

    @Column(name = "nomme_le", nullable = false)
    private Instant nommeLe;

    protected PartenaireAuPlanJpa() {
    }

    static PartenaireAuPlanJpa de(PartenaireAuPlan nomination) {
        PartenaireAuPlanJpa ligne = new PartenaireAuPlanJpa();
        ligne.identifiant = nomination.identifiant();
        ligne.etablissement = nomination.etablissement().code();
        ligne.plan = nomination.vise().plan();
        ligne.usager = nomination.vise().usager().valeur();
        ligne.partenaire = nomination.engagement().partenaire();
        ligne.role = nomination.engagement().role();
        ligne.personneRessource = nomination.engagement().personneRessource().orElse(null);
        ligne.nommePar = nomination.nomination().par();
        ligne.nommeLe = nomination.nomination().le();
        return ligne;
    }

    /** La nomination relue, avec son retrait s'il en a un. */
    PartenaireAuPlan versDomaine(RetraitDePartenaireAuPlanJpa retrait) {
        return new PartenaireAuPlan(identifiant, new IdentifiantEtablissement(etablissement),
                new PlanVise(plan, new IdentifiantUsager(usager)), new PartenaireAuPlan.Engagement(partenaire, role,
                Optional.ofNullable(personneRessource)), new InscriptionAuPlan(nommePar, nommeLe),
                Optional.ofNullable(retrait).map(RetraitAuPlanEnBase::versDomaine));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
