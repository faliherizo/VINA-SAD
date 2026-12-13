package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.InvitationAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.NatureDAvis;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un avis qu'une invitation au portail signalait (critère 8.6; ADR-0059, Liquibase 103), en ajout seul : la clé est
 * l'invitation et l'avis lui-même — sa nature, sa référence et son instant.
 */
@Entity
@Immutable
@Table(name = "invitation_au_portail_avis")
@IdClass(AvisDInvitationAuPortailJpa.Cle.class)
public class AvisDInvitationAuPortailJpa extends EntiteAIdentifiantAttribue<AvisDInvitationAuPortailJpa.Cle> {

    @Id
    @Column(name = "invitation_id")
    private UUID invitation;

    @Id
    @Enumerated(EnumType.STRING)
    @Column(name = "nature", length = 40)
    private NatureDAvis nature;

    @Id
    @Column(name = "reference")
    private UUID reference;

    @Id
    @Column(name = "le")
    private Instant le;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    protected AvisDInvitationAuPortailJpa() {
    }

    static AvisDInvitationAuPortailJpa de(InvitationAuPortail invitation, InvitationAuPortail.CleDAvis avis) {
        AvisDInvitationAuPortailJpa ligne = new AvisDInvitationAuPortailJpa();
        ligne.invitation = invitation.identifiant();
        ligne.etablissement = invitation.etablissement().code();
        ligne.nature = avis.nature();
        ligne.reference = avis.reference();
        ligne.le = avis.le();
        return ligne;
    }

    InvitationAuPortail.CleDAvis versDomaine() {
        return new InvitationAuPortail.CleDAvis(nature, reference, le);
    }

    @Override
    public Cle getId() {
        return new Cle(invitation, nature, reference, le);
    }

    /** Clé composite : l'invitation, puis la nature, la référence et l'instant de l'avis. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID invitation;
        private NatureDAvis nature;
        private UUID reference;
        private Instant le;

        public Cle() {
        }

        public Cle(UUID invitation, NatureDAvis nature, UUID reference, Instant le) {
            this.invitation = invitation;
            this.nature = nature;
            this.reference = reference;
            this.le = le;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(invitation, cle.invitation) && nature == cle.nature
                    && Objects.equals(reference, cle.reference) && Objects.equals(le, cle.le);
        }

        @Override
        public int hashCode() {
            return Objects.hash(invitation, nature, reference, le);
        }
    }
}
