package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.Participant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un participant assigné à une occurrence (critère 5.3; Liquibase 086), en ajout seul : l'assignation et ses
 * avertissements acceptés sont une trace. Un intervenant n'est assigné qu'une fois à une occurrence (contrainte
 * d'unicité de la base).
 */
@Entity
@Immutable
@Table(name = "participant_occurrence")
public class ParticipantDOccurrenceJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrence;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usager;

    @Column(name = "intervenant", length = 128, nullable = false)
    private String intervenant;

    @Column(name = "assigne_par", length = 128, nullable = false)
    private String assignePar;

    @Column(name = "assigne_a", nullable = false)
    private Instant assigneA;

    @Column(name = "motif_acceptation", length = 512)
    private String motifAcceptation;

    protected ParticipantDOccurrenceJpa() {
    }

    static ParticipantDOccurrenceJpa de(UUID identifiant, OccurrenceDIntervention occurrence, Participant participant) {
        ParticipantDOccurrenceJpa ligne = new ParticipantDOccurrenceJpa();
        ligne.identifiant = identifiant;
        ligne.occurrence = occurrence.identifiant();
        ligne.etablissement = occurrence.etablissement().code();
        ligne.usager = occurrence.usager().map(IdentifiantUsager::valeur).orElse(null);
        ligne.intervenant = participant.intervenant();
        ligne.assignePar = participant.assignePar();
        ligne.assigneA = participant.assigneA();
        ligne.motifAcceptation = participant.motifDAcceptation();
        return ligne;
    }

    UUID identifiant() {
        return identifiant;
    }

    UUID occurrence() {
        return occurrence;
    }

    String intervenant() {
        return intervenant;
    }

    String etablissement() {
        return etablissement;
    }

    UUID usager() {
        return usager;
    }

    Participant versDomaine(List<Conflit> avertissementsAcceptes) {
        return new Participant(intervenant, assignePar, assigneA, motifAcceptation, avertissementsAcceptes);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
