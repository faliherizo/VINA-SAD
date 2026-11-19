package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;

/** Territoire de desserte. Clé composite code + établissement : le code n'est unique qu'en son sein. */
@Entity
@Table(name = "territoire")
@IdClass(TerritoireJpa.Cle.class)
public class TerritoireJpa {

    @Id
    @Column(name = "code", length = 64)
    private String code;

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "libelle", nullable = false, length = 256)
    private String libelle;

    @Column(name = "actif", nullable = false)
    private boolean actif = true;

    public boolean isActif() { return actif; }
    public void setActif(boolean actif) { this.actif = actif; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getLibelle() { return libelle; }
    public void setLibelle(String libelle) { this.libelle = libelle; }

    public static class Cle implements Serializable {
        private String code;
        private String etablissement;

        public Cle() {
        }

        public Cle(String code, String etablissement) {
            this.code = code;
            this.etablissement = etablissement;
        }

        @Override
        public boolean equals(Object autre) {
            if (this == autre) {
                return true;
            }
            if (!(autre instanceof Cle cle)) {
                return false;
            }
            return Objects.equals(code, cle.code) && Objects.equals(etablissement, cle.etablissement);
        }

        @Override
        public int hashCode() {
            return Objects.hash(code, etablissement);
        }
    }
}
