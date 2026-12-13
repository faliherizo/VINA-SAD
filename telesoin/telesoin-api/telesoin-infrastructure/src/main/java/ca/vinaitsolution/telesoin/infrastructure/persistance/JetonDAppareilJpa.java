package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;

/**
 * Un appareil mobile enregistré pour les notifications poussées (ADR-0095, Liquibase 136) : un jeton par établissement,
 * dont le dernier enregistrement fait foi ({@link JetonsDAppareilRepository#enregistrer}).
 */
@Entity
@Table(name = "jeton_d_appareil")
@IdClass(JetonDAppareilJpa.Cle.class)
public class JetonDAppareilJpa {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "jeton", length = 260)
    private String jeton;

    @Column(name = "utilisateur", length = 128, nullable = false)
    private String utilisateur;

    @Column(name = "plateforme", length = 10, nullable = false)
    private String plateforme;

    @Column(name = "enregistre_le", nullable = false)
    private Instant enregistreLe;

    protected JetonDAppareilJpa() {
    }

    JetonDAppareil versDomaine() {
        return new JetonDAppareil(new IdentifiantEtablissement(etablissement), utilisateur, jeton,
                JetonDAppareil.Plateforme.valueOf(plateforme), enregistreLe);
    }

    /** Clé composite : l'établissement et le jeton de la passerelle. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private String jeton;

        public Cle() {
        }

        public Cle(String etablissement, String jeton) {
            this.etablissement = etablissement;
            this.jeton = jeton;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(jeton, cle.jeton);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, jeton);
        }
    }
}
