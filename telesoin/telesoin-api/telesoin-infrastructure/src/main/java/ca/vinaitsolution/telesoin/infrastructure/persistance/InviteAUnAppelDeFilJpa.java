package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.EtatDeLInvite;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Un compte invité à un appel de fil (ADR-0182, Liquibase 224) : son état et ses instants se rangent avec l'appel
 * ({@link InvitesAUnAppelDeFilRepository#ranger}).
 */
@Entity
@Table(name = "invite_a_un_appel_de_fil")
@IdClass(InviteAUnAppelDeFilJpa.Cle.class)
public class InviteAUnAppelDeFilJpa {

    @Id
    @Column(name = "appel_id")
    private UUID appel;

    @Id
    @Column(name = "compte", length = 128)
    private String compte;

    @Column(name = "etablissement", length = 32, nullable = false, updatable = false)
    private String etablissement;

    @Column(name = "etat", length = 16, nullable = false)
    private String etat;

    @Column(name = "rejoint_le")
    private Instant rejointLe;

    @Column(name = "parti_le")
    private Instant partiLe;

    protected InviteAUnAppelDeFilJpa() {
    }

    UUID appel() {
        return appel;
    }

    AppelDeFil.Invite versDomaine() {
        return new AppelDeFil.Invite(compte, EtatDeLInvite.valueOf(etat), Optional.ofNullable(rejointLe),
                Optional.ofNullable(partiLe));
    }

    /** Clé composite : l'appel et le compte invité. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID appel;
        private String compte;

        public Cle() {
        }

        public Cle(UUID appel, String compte) {
            this.appel = appel;
            this.compte = compte;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(appel, cle.appel) && Objects.equals(compte, cle.compte);
        }

        @Override
        public int hashCode() {
            return Objects.hash(appel, compte);
        }
    }
}
