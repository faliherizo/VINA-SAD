package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

/** Période d'activation d'un module pour un établissement (US-104). */
@Entity
@Table(name = "tenant_module")
@IdClass(ModuleDuTenantJpa.Cle.class)
public class ModuleDuTenantJpa {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "module_cle", length = 41)
    private String moduleCle;

    @Column(name = "effectif_du", nullable = false)
    private LocalDate effectifDu;

    @Column(name = "effectif_au")
    private LocalDate effectifAu;

    protected ModuleDuTenantJpa() {
    }

    ModuleDuTenantJpa(String etablissement, String moduleCle, LocalDate effectifDu,
                      LocalDate effectifAu) {
        this.etablissement = etablissement;
        this.moduleCle = moduleCle;
        this.effectifDu = effectifDu;
        this.effectifAu = effectifAu;
    }

    String moduleCle() { return moduleCle; }
    LocalDate effectifDu() { return effectifDu; }
    LocalDate effectifAu() { return effectifAu; }

    /** Clé composite : un module figure au plus une fois par établissement. */
    public static class Cle implements Serializable {
        private String etablissement;
        private String moduleCle;

        public Cle() {
        }

        public Cle(String etablissement, String moduleCle) {
            this.etablissement = etablissement;
            this.moduleCle = moduleCle;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(moduleCle, cle.moduleCle);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, moduleCle);
        }
    }
}
