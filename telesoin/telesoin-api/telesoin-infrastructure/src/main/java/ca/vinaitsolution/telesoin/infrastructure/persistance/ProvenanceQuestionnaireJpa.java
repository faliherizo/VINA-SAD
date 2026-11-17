package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** Provenance d'un questionnaire, une ligne par code et par établissement. */
@Entity
@Table(name = "provenance_questionnaire")
public class ProvenanceQuestionnaireJpa {

    @EmbeddedId
    private Cle cle;

    @Column(name = "licence", nullable = false, length = 32)
    private String licence;

    @Column(name = "source", length = 200)
    private String source;

    @Column(name = "reference", length = 400)
    private String reference;

    @Column(name = "confirme_par", length = 64)
    private String confirmePar;

    @Column(name = "confirme_a")
    private Instant confirmeA;

    public Cle getCle() { return cle; }
    public void setCle(Cle cle) { this.cle = cle; }

    public String getLicence() { return licence; }
    public void setLicence(String licence) { this.licence = licence; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }

    public String getConfirmePar() { return confirmePar; }
    public void setConfirmePar(String confirmePar) { this.confirmePar = confirmePar; }

    public Instant getConfirmeA() { return confirmeA; }
    public void setConfirmeA(Instant confirmeA) { this.confirmeA = confirmeA; }

    /** Le code seul ne suffit pas : deux établissements nomment volontiers leur instrument pareil. */
    @Embeddable
    public static class Cle implements Serializable {

        @Column(name = "etablissement", nullable = false, length = 32)
        private String etablissement;

        @Column(name = "code", nullable = false, length = 64)
        private String code;

        public Cle() {
        }

        public Cle(String etablissement, String code) {
            this.etablissement = etablissement;
            this.code = code;
        }

        public String getEtablissement() { return etablissement; }
        public void setEtablissement(String etablissement) { this.etablissement = etablissement; }

        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }

        @Override
        public boolean equals(Object autre) {
            if (this == autre) {
                return true;
            }
            if (!(autre instanceof Cle cle)) {
                return false;
            }
            return Objects.equals(etablissement, cle.etablissement) && Objects.equals(code, cle.code);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, code);
        }
    }
}
