package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/** Une portée d'un accès de soutien (critère 16.7, Liquibase 083), en ajout seul : ce que l'accès permet de voir. */
@Entity
@Immutable
@Table(name = "acces_de_soutien_portee")
@IdClass(PorteeDAccesDeSoutienJpa.Cle.class)
public class PorteeDAccesDeSoutienJpa extends EntiteAIdentifiantAttribue<PorteeDAccesDeSoutienJpa.Cle> {

    @Id
    @Column(name = "acces")
    private UUID acces;

    @Id
    @Column(name = "portee", length = 16)
    private String portee;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    protected PorteeDAccesDeSoutienJpa() {
    }

    static PorteeDAccesDeSoutienJpa de(UUID acces, IdentifiantEtablissement etablissement, PorteeDuSoutien portee) {
        PorteeDAccesDeSoutienJpa ligne = new PorteeDAccesDeSoutienJpa();
        ligne.acces = acces;
        ligne.portee = portee.name();
        ligne.etablissement = etablissement.code();
        return ligne;
    }

    PorteeDuSoutien versDomaine() {
        return PorteeDuSoutien.valueOf(portee);
    }

    @Override
    public Cle getId() {
        return new Cle(acces, portee);
    }

    /** Clé composite : l'accès et la portée accordée. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID acces;
        private String portee;

        public Cle() {
        }

        Cle(UUID acces, String portee) {
            this.acces = acces;
            this.portee = portee;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(acces, cle.acces) && Objects.equals(portee, cle.portee);
        }

        @Override
        public int hashCode() {
            return Objects.hash(acces, portee);
        }
    }
}
