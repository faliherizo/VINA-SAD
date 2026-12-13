package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.ReleveDuRecu;
import ca.vinaitsolution.telesoin.domain.notification.TentativeDeLivraison;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une ligne du journal des livraisons de notifications (ADR-0095, Liquibase 136) : une tentative de livraison, ou la
 * relecture d'un reçu de la passerelle à sa suite (ADR-0109, Liquibase 148). En ajout seul, rangée par son numéro dans
 * l'envoi.
 */
@Entity
@Immutable
@Table(name = "livraison_de_notification")
@IdClass(LivraisonDeNotificationJpa.Cle.class)
public class LivraisonDeNotificationJpa extends EntiteAIdentifiantAttribue<LivraisonDeNotificationJpa.Cle> {

    /** Le journal le dit en 500 caractères au plus : une réponse de passerelle plus longue est tronquée. */
    static final int DETAIL_MAXIMAL = 500;

    @Id
    @Column(name = "envoi_id")
    private UUID envoi;

    @Id
    @Column(name = "numero")
    private int numero;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "le", nullable = false)
    private Instant le;

    @Column(name = "issue", length = 20, nullable = false)
    private String issue;

    @Column(name = "detail", length = DETAIL_MAXIMAL, nullable = false)
    private String detail;

    protected LivraisonDeNotificationJpa() {
    }

    private LivraisonDeNotificationJpa(UUID envoi, int numero, String etablissement, Instant le, String issue,
                                       String detail) {
        this.envoi = envoi;
        this.numero = numero;
        this.etablissement = etablissement;
        this.le = le;
        this.issue = issue;
        this.detail = detail.length() <= DETAIL_MAXIMAL ? detail : detail.substring(0, DETAIL_MAXIMAL);
    }

    /** La ligne d'une tentative de livraison de l'envoi de cet établissement. */
    static LivraisonDeNotificationJpa tentative(TentativeDeLivraison tentative, String etablissement) {
        return new LivraisonDeNotificationJpa(tentative.envoi(), tentative.numero(), etablissement, tentative.le(),
                tentative.issue().name(), tentative.detail());
    }

    /** La ligne de la relecture d'un reçu, à ce rang du journal de son envoi. */
    static LivraisonDeNotificationJpa releve(ReleveDuRecu releve, int numero) {
        return new LivraisonDeNotificationJpa(releve.recu().envoi(), numero, releve.recu().etablissement().code(),
                releve.le(), releve.issue().name(), releve.detail());
    }

    @Override
    public Cle getId() {
        return new Cle(envoi, numero);
    }

    /** Clé composite : l'envoi et le numéro de la ligne dans son journal. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID envoi;
        private int numero;

        public Cle() {
        }

        public Cle(UUID envoi, int numero) {
            this.envoi = envoi;
            this.numero = numero;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(envoi, cle.envoi) && numero == cle.numero;
        }

        @Override
        public int hashCode() {
            return Objects.hash(envoi, numero);
        }
    }
}
