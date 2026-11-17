package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/** Une valeur fixée d'un paramètre d'établissement (DYN-05); jamais modifiée. */
@Entity
@Table(name = "parametre_etablissement")
@IdClass(ParametreEtablissementJpa.Cle.class)
public class ParametreEtablissementJpa {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "module_cle", length = 41)
    private String moduleCle;

    @Id
    @Column(name = "cle", length = 63)
    private String cle;

    @Id
    @Column(name = "saisie_a")
    private Instant saisieA;

    @Column(name = "valeur", length = 500, nullable = false, updatable = false)
    private String valeur;

    @Column(name = "effectif_du", nullable = false, updatable = false)
    private LocalDate effectifDu;

    @Column(name = "auteur", length = 128, nullable = false, updatable = false)
    private String auteur;

    protected ParametreEtablissementJpa() {
    }

    ParametreEtablissementJpa(String etablissement, String moduleCle, String cle, Instant saisieA, String valeur,
                              LocalDate effectifDu, String auteur) {
        this.etablissement = etablissement;
        this.moduleCle = moduleCle;
        this.cle = cle;
        this.saisieA = saisieA;
        this.valeur = valeur;
        this.effectifDu = effectifDu;
        this.auteur = auteur;
    }

    String cle() { return cle; }
    Instant saisieA() { return saisieA; }
    String valeur() { return valeur; }
    LocalDate effectifDu() { return effectifDu; }
    String auteur() { return auteur; }

    /** Clé composite : une saisie par établissement, module, paramètre et instant. */
    public static class Cle implements Serializable {
        private String etablissement;
        private String moduleCle;
        private String cle;
        private Instant saisieA;

        public Cle() {
        }

        public Cle(String etablissement, String moduleCle, String cle, Instant saisieA) {
            this.etablissement = etablissement;
            this.moduleCle = moduleCle;
            this.cle = cle;
            this.saisieA = saisieA;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle c && Objects.equals(etablissement, c.etablissement)
                    && Objects.equals(moduleCle, c.moduleCle) && Objects.equals(cle, c.cle)
                    && Objects.equals(saisieA, c.saisieA);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, moduleCle, cle, saisieA);
        }
    }
}
