package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/** Version publiée d'une fiche éducative. Jamais modifiée après écriture (AD-23). */
@Entity
@Table(name = "fiche_educative")
@IdClass(FicheEducativeJpa.Cle.class)
public class FicheEducativeJpa {

    @Id
    @Column(name = "code", length = 64)
    private String code;

    @Id
    @Column(name = "numero_version")
    private int numeroVersion;

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Column(name = "titre", nullable = false, length = 256)
    private String titre;

    @Column(name = "resume", length = 1024)
    private String resume;

    // 20 000 caractères : exactement le plafond que le domaine impose à une fiche. Une colonne
    // « text » sans borne laisserait la base accepter ce que le domaine refuse.
    @Column(name = "contenu", nullable = false, length = 20_000)
    private String contenu;

    @Column(name = "langue", nullable = false, length = 16)
    private String langue;

    @Column(name = "publiee_a", nullable = false)
    private Instant publieeA;

    @Column(name = "publiee_par", nullable = false, length = 128)
    private String publieePar;

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public int getNumeroVersion() { return numeroVersion; }
    public void setNumeroVersion(int numeroVersion) { this.numeroVersion = numeroVersion; }
    public String getEtablissement() { return etablissement; }
    public void setEtablissement(String etablissement) { this.etablissement = etablissement; }
    public String getTitre() { return titre; }
    public void setTitre(String titre) { this.titre = titre; }
    public String getResume() { return resume; }
    public void setResume(String resume) { this.resume = resume; }
    public String getContenu() { return contenu; }
    public void setContenu(String contenu) { this.contenu = contenu; }
    public String getLangue() { return langue; }
    public void setLangue(String langue) { this.langue = langue; }
    public Instant getPublieeA() { return publieeA; }
    public void setPublieeA(Instant publieeA) { this.publieeA = publieeA; }
    public String getPublieePar() { return publieePar; }
    public void setPublieePar(String publieePar) { this.publieePar = publieePar; }

    public static class Cle implements Serializable {
        private String code;
        private int numeroVersion;
        private String etablissement;

        public Cle() {
        }

        public Cle(String code, int numeroVersion, String etablissement) {
            this.code = code;
            this.numeroVersion = numeroVersion;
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
            return numeroVersion == cle.numeroVersion && Objects.equals(code, cle.code)
                    && Objects.equals(etablissement, cle.etablissement);
        }

        @Override
        public int hashCode() {
            return Objects.hash(code, numeroVersion, etablissement);
        }
    }
}
