package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * L'en-tête d'un service rendu (critères 7.1 à 7.5, Liquibase 089; ADR-0043) : ce qu'il cite de la planification,
 * figé à la confirmation. En ajout seul, comme ses versions, ses tâches et ses décisions.
 */
@Entity
@Immutable
@Table(name = "service_rendu")
public class ServiceRenduJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usagerId;

    @Column(name = "equipe_id", nullable = false)
    private UUID equipeId;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrenceId;

    @Column(name = "intervention_id", nullable = false)
    private UUID interventionId;

    protected ServiceRenduJpa() {
    }

    static ServiceRenduJpa de(ServiceRendu service) {
        ServiceRendu.Entete entete = service.entete();
        ServiceRenduJpa ligne = new ServiceRenduJpa();
        ligne.identifiant = entete.identifiant();
        ligne.etablissement = entete.etablissement().code();
        ligne.usagerId = entete.usager().map(IdentifiantUsager::valeur).orElse(null);
        ligne.equipeId = entete.equipe().valeur();
        ligne.occurrenceId = entete.occurrence();
        ligne.interventionId = entete.intervention();
        return ligne;
    }

    ServiceRendu.Entete entete() {
        return new ServiceRendu.Entete(identifiant, new IdentifiantEtablissement(etablissement), occurrenceId,
                interventionId, new IdentifiantEquipe(equipeId), Optional.ofNullable(usagerId).map(IdentifiantUsager::new));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
