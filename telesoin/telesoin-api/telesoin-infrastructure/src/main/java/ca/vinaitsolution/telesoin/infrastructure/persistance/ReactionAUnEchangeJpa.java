package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import ca.vinaitsolution.telesoin.domain.communication.echanges.Reaction;
import ca.vinaitsolution.telesoin.domain.communication.echanges.ReactionPosee;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un geste de réaction à un message d'échange — posée ou retirée (ADR-0182, Liquibase 224), en ajout seul : la réaction
 * en vigueur est le dernier geste ({@link ReactionsAUnEchangeRepository#enVigueur}).
 */
@Entity
@Immutable
@Table(name = "reaction_a_un_echange")
public class ReactionAUnEchangeJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "fil_id", nullable = false)
    private UUID fil;

    @Column(name = "message_id", nullable = false)
    private UUID message;

    @Column(name = "compte", length = 128, nullable = false)
    private String compte;

    @Column(name = "reaction", length = 16, nullable = false)
    private String reaction;

    @Column(name = "posee", nullable = false)
    private boolean posee;

    @Column(name = "geste_le", nullable = false)
    private Instant gesteLe;

    protected ReactionAUnEchangeJpa() {
    }

    static ReactionAUnEchangeJpa de(DepotEchanges.GesteDeReaction geste) {
        ReactionAUnEchangeJpa ligne = new ReactionAUnEchangeJpa();
        ligne.identifiant = geste.identifiant();
        ligne.etablissement = geste.etablissement().code();
        ligne.fil = geste.fil();
        ligne.message = geste.reaction().message();
        ligne.compte = geste.reaction().compte();
        ligne.reaction = geste.reaction().reaction().name();
        ligne.posee = geste.posee();
        ligne.gesteLe = geste.le();
        return ligne;
    }

    ReactionPosee versDomaine() {
        return new ReactionPosee(message, compte, Reaction.valueOf(reaction));
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
