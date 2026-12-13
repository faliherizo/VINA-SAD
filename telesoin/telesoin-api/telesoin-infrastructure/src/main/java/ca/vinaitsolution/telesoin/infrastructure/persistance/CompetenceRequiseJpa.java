package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une compétence requise par une intervention planifiée (critère 5.3; Liquibase 086), en ajout seul avec elle. */
@Entity
@Immutable
@Table(name = "intervention_competence_requise")
public class CompetenceRequiseJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "intervention_id", nullable = false)
    private UUID intervention;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usager;

    @Column(name = "competence_valeur_id", nullable = false)
    private UUID competence;

    protected CompetenceRequiseJpa() {
    }

    static CompetenceRequiseJpa de(UUID identifiant, InterventionPlanifiee intervention, IdentifiantValeur competence) {
        CompetenceRequiseJpa ligne = new CompetenceRequiseJpa();
        ligne.identifiant = identifiant;
        ligne.intervention = intervention.identifiant();
        ligne.etablissement = intervention.etablissement().code();
        ligne.usager = intervention.usager().map(IdentifiantUsager::valeur).orElse(null);
        ligne.competence = competence.valeur();
        return ligne;
    }

    UUID intervention() {
        return intervention;
    }

    IdentifiantValeur competence() {
        return new IdentifiantValeur(competence);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
