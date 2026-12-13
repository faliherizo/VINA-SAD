package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Un appareil inscrit à la sonnerie des appels d'un dossier (US-634, ADR-0251, Liquibase 390 / 391).
 *
 * <p>La clé est l'empreinte SHA-256 du jeton, non le jeton : un jeton FCM peut dépasser ce que SQL Server admet dans
 * une clé d'index (900 octets), et l'empreinte a la même longueur sur les deux voies.
 */
@Entity
@Table(name = "appareil_de_sonnerie")
@IdClass(AppareilDeSonnerieJpa.Cle.class)
public class AppareilDeSonnerieJpa extends EntiteAIdentifiantAttribue<AppareilDeSonnerieJpa.Cle> {

    @Id
    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Id
    @Column(name = "empreinte_du_jeton", length = 64, nullable = false)
    private String empreinteDuJeton;

    @Column(name = "jeton", length = 4096, nullable = false)
    private String jeton;

    @Column(name = "voie", length = 16, nullable = false)
    private String voie;

    @Column(name = "utilisateur", length = 128, nullable = false)
    private String utilisateur;

    @Column(name = "usager_id", nullable = false)
    private UUID usagerId;

    @Column(name = "enregistre_le", nullable = false)
    private Instant enregistreLe;

    protected AppareilDeSonnerieJpa() {
    }

    AppareilDeSonnerieJpa(String etablissement, String empreinteDuJeton) {
        this.etablissement = etablissement;
        this.empreinteDuJeton = empreinteDuJeton;
    }

    @Override
    public Cle getId() {
        return new Cle(etablissement, empreinteDuJeton);
    }

    String etablissement() { return etablissement; }
    String jeton() { return jeton; }
    String voie() { return voie; }
    String utilisateur() { return utilisateur; }
    UUID usagerId() { return usagerId; }
    Instant enregistreLe() { return enregistreLe; }

    /** Reporte l'inscription : le jeton passe à cette personne, ce dossier et cette date. */
    void inscrire(String jeton, String voie, String utilisateur, UUID usagerId, Instant enregistreLe) {
        this.jeton = jeton;
        this.voie = voie;
        this.utilisateur = utilisateur;
        this.usagerId = usagerId;
        this.enregistreLe = enregistreLe;
    }

    /** Clé composite : un jeton figure au plus une fois par établissement. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private String empreinteDuJeton;

        public Cle() {
        }

        public Cle(String etablissement, String empreinteDuJeton) {
            this.etablissement = etablissement;
            this.empreinteDuJeton = empreinteDuJeton;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(empreinteDuJeton, cle.empreinteDuJeton);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, empreinteDuJeton);
        }
    }
}
