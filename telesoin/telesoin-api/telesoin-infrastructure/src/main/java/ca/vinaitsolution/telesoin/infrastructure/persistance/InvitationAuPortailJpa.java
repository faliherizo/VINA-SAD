package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.InvitationAuPortail;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une invitation au portail partenaire (critère 8.6; ADR-0059, Liquibase 103), en ajout seul; les avis qu'elle
 * signalait sont ses lignes filles ({@link AvisDInvitationAuPortailJpa}).
 */
@Entity
@Immutable
@Table(name = "invitation_au_portail")
public class InvitationAuPortailJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "partenaire_id", nullable = false)
    private UUID partenaire;

    @Column(name = "destinataire", length = 254, nullable = false)
    private String destinataire;

    @Column(name = "emise_le", nullable = false)
    private Instant emiseLe;

    @Column(name = "remise", nullable = false)
    private boolean remise;

    protected InvitationAuPortailJpa() {
    }

    static InvitationAuPortailJpa de(InvitationAuPortail invitation) {
        InvitationAuPortailJpa ligne = new InvitationAuPortailJpa();
        ligne.identifiant = invitation.identifiant();
        ligne.etablissement = invitation.etablissement().code();
        ligne.partenaire = invitation.partenaire();
        ligne.destinataire = invitation.destinataire();
        ligne.emiseLe = invitation.emiseLe();
        ligne.remise = invitation.remise();
        return ligne;
    }

    @Override
    public UUID getId() {
        return identifiant;
    }
}
