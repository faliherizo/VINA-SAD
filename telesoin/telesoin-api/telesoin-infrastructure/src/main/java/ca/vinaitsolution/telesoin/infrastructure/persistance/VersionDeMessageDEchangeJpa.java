package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.MessageDEchange;
import ca.vinaitsolution.telesoin.domain.communication.echanges.VersionDuTexte;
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

/** Une version du texte d'un message d'échange (ADR-0182, Liquibase 224), en ajout seul : rien ne se réécrit. */
@Entity
@Immutable
@Table(name = "version_de_message_d_echange")
@IdClass(VersionDeMessageDEchangeJpa.Cle.class)
public class VersionDeMessageDEchangeJpa extends EntiteAIdentifiantAttribue<VersionDeMessageDEchangeJpa.Cle> {

    @Id
    @Column(name = "message_id")
    private UUID message;

    @Id
    @Column(name = "numero")
    private int numero;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "texte", length = 4000, nullable = false)
    private String texte;

    @Column(name = "ecrite_le", nullable = false)
    private Instant ecriteLe;

    protected VersionDeMessageDEchangeJpa() {
    }

    static VersionDeMessageDEchangeJpa de(MessageDEchange message, VersionDuTexte version) {
        VersionDeMessageDEchangeJpa ligne = new VersionDeMessageDEchangeJpa();
        ligne.message = message.identifiant();
        ligne.numero = version.numero();
        ligne.etablissement = message.etablissement().code();
        ligne.texte = version.texte();
        ligne.ecriteLe = version.ecriteLe();
        return ligne;
    }

    UUID message() {
        return message;
    }

    VersionDuTexte versDomaine() {
        return new VersionDuTexte(numero, texte, ecriteLe);
    }

    @Override
    public Cle getId() {
        return new Cle(message, numero);
    }

    /** Clé composite : le message et le numéro de la version. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID message;
        private int numero;

        public Cle() {
        }

        public Cle(UUID message, int numero) {
            this.message = message;
            this.numero = numero;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(message, cle.message) && numero == cle.numero;
        }

        @Override
        public int hashCode() {
            return Objects.hash(message, numero);
        }
    }
}
