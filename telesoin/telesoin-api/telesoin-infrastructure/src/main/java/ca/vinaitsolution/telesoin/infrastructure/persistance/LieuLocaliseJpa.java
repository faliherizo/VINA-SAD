package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import org.hibernate.annotations.Immutable;

/**
 * Une adresse déjà localisée par le géocodeur (ADR-0062, Liquibase 106) : une adresse ne se géocode qu'une fois par
 * établissement. La ligne ne s'écrit que par {@link LieuxLocalisesRepository#retenir}, qui laisse la première faire foi;
 * elle ne se réécrit jamais, d'où {@link Immutable}.
 */
@Entity
@Immutable
@Table(name = "lieu_localise")
@IdClass(LieuLocaliseJpa.Cle.class)
public class LieuLocaliseJpa {

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "adresse", length = 300)
    private String adresse;

    @Column(name = "latitude", nullable = false)
    private double latitude;

    @Column(name = "longitude", nullable = false)
    private double longitude;

    @Column(name = "localise_le", nullable = false)
    private Instant localiseLe;

    protected LieuLocaliseJpa() {
    }

    Coordonnees versDomaine() {
        return new Coordonnees(latitude, longitude);
    }

    /** Clé composite : l'établissement et l'adresse normalisée. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private String adresse;

        public Cle() {
        }

        public Cle(String etablissement, String adresse) {
            this.etablissement = etablissement;
            this.adresse = adresse;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(adresse, cle.adresse);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, adresse);
        }
    }
}
