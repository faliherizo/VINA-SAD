package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.organisation.PortDAttache;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

/**
 * Port d'attache d'un intervenant (critère 1.3) : une ligne par intervenant et par établissement. Chaque changement
 * est historisé par la base (déclencheur {@code historiser_port_d_attache}, {@code historique_port_d_attache}).
 */
@Entity
@Table(name = "port_d_attache")
@IdClass(PortDAttacheJpa.Cle.class)
public class PortDAttacheJpa {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "intervenant", length = 128)
    private String intervenant;

    @Column(name = "code_point_de_service", length = 64, nullable = false)
    private String codePointDeService;

    protected PortDAttacheJpa() {
    }

    PortDAttacheJpa(PortDAttache port) {
        this.etablissement = port.etablissement().code();
        this.intervenant = port.intervenant();
        this.codePointDeService = port.codeUnite();
    }

    /** Rattache l'intervenant à une autre unité; sans effet si c'est déjà la sienne. */
    void rattacherA(String unite) {
        this.codePointDeService = unite;
    }

    PortDAttache versDomaine() {
        return new PortDAttache(new IdentifiantEtablissement(etablissement), intervenant, codePointDeService);
    }

    /** Clé composite : un intervenant a au plus un port d'attache par établissement. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private String intervenant;

        public Cle() {
        }

        public Cle(String etablissement, String intervenant) {
            this.etablissement = etablissement;
            this.intervenant = intervenant;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(intervenant, cle.intervenant);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, intervenant);
        }
    }
}
