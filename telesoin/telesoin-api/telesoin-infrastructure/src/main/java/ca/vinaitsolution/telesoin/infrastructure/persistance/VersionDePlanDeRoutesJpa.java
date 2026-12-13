package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une version du plan de routes d'une équipe pour un jour (critère 6.6; ADR-0062, Liquibase 106), en ajout seul : la
 * route planifiée ne se réécrit pas. Deux versions d'un même jour ne prennent pas le même numéro (contrainte
 * d'unicité de la base).
 */
@Entity
@Immutable
@Table(name = "version_de_plan_de_routes")
public class VersionDePlanDeRoutesJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "equipe_id", nullable = false)
    private UUID equipe;

    @Column(name = "jour", nullable = false)
    private LocalDate jour;

    @Column(name = "numero", nullable = false)
    private int numero;

    @Enumerated(EnumType.STRING)
    @Column(name = "origine", length = 16, nullable = false)
    private VersionDePlan.Origine origine;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    @Column(name = "motif", length = 500)
    private String motif;

    protected VersionDePlanDeRoutesJpa() {
    }

    static VersionDePlanDeRoutesJpa de(VersionDePlan version) {
        VersionDePlanDeRoutesJpa ligne = new VersionDePlanDeRoutesJpa();
        ligne.identifiant = version.identifiant();
        ligne.etablissement = version.etablissement().code();
        ligne.equipe = version.equipe().valeur();
        ligne.jour = version.jour();
        ligne.numero = version.numero();
        ligne.origine = version.origine();
        ligne.par = version.par();
        ligne.le = version.le();
        ligne.motif = version.motif();
        return ligne;
    }

    UUID identifiant() {
        return identifiant;
    }

    IdentifiantEquipe equipe() {
        return new IdentifiantEquipe(equipe);
    }

    LocalDate jour() {
        return jour;
    }

    VersionDePlan versDomaine(PlanDeRoutes plan) {
        return new VersionDePlan(identifiant, new IdentifiantEtablissement(etablissement), new IdentifiantEquipe(equipe),
                jour, numero, origine, par, le, motif, plan);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
