package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un avertissement qu'une assignation a accepté, à son rang (critère 5.3; Liquibase 086, 098, 225 à 227), en ajout
 * seul avec son participant : sa nature, sa gravité et sa preuve.
 */
@Entity
@Immutable
@Table(name = "avertissement_accepte")
public class AvertissementAccepteJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "participant_id", nullable = false)
    private UUID participant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "usager_id")
    private UUID usager;

    @Column(name = "rang", nullable = false)
    private int rang;

    @Embedded
    private ConflitAccepteEnBase conflit;

    protected AvertissementAccepteJpa() {
    }

    /** L'avertissement que ce participant a accepté, à son rang parmi les siens. */
    static AvertissementAccepteJpa de(UUID identifiant, ParticipantDOccurrenceJpa participant, int rang,
                                      Conflit accepte) {
        AvertissementAccepteJpa ligne = new AvertissementAccepteJpa();
        ligne.identifiant = identifiant;
        ligne.participant = participant.identifiant();
        ligne.etablissement = participant.etablissement();
        ligne.usager = participant.usager();
        ligne.rang = rang;
        ligne.conflit = ConflitAccepteEnBase.de(accepte);
        return ligne;
    }

    UUID participant() {
        return participant;
    }

    Conflit versDomaine(String intervenant) {
        return conflit.versDomaine(intervenant);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
