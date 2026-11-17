package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

/** Un réglage saisi d'un module pour un établissement (DYN-SA-05). */
@Entity
@Table(name = "tenant_module_reglage")
@IdClass(ReglageDeModuleJpa.Cle.class)
public class ReglageDeModuleJpa {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "module_cle", length = 41)
    private String moduleCle;

    @Id
    @Column(name = "reglage", length = 63)
    private String reglage;

    @Column(name = "valeur", length = 500, nullable = false)
    private String valeur;

    protected ReglageDeModuleJpa() {
    }

    ReglageDeModuleJpa(String etablissement, String moduleCle, String reglage, String valeur) {
        this.etablissement = etablissement;
        this.moduleCle = moduleCle;
        this.reglage = reglage;
        this.valeur = valeur;
    }

    String reglage() { return reglage; }
    String valeur() { return valeur; }

    /** Clé composite : un réglage figure au plus une fois par module et par établissement. */
    public static class Cle implements Serializable {
        private String etablissement;
        private String moduleCle;
        private String reglage;

        public Cle() {
        }

        public Cle(String etablissement, String moduleCle, String reglage) {
            this.etablissement = etablissement;
            this.moduleCle = moduleCle;
            this.reglage = reglage;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(moduleCle, cle.moduleCle) && Objects.equals(reglage, cle.reglage);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, moduleCle, reglage);
        }
    }
}
