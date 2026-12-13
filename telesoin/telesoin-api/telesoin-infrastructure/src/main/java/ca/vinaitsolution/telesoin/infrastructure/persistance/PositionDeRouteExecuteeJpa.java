package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.PositionDeTrace;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import org.hibernate.annotations.Immutable;

/**
 * Une position relevée sur la route exécutée d'un intervenant (critère 6.6; ADR-0207, Liquibase 247), au cent-millième
 * de degré que la colonne garde. Elle ne s'écrit que par {@link TracesExecuteesRepository#ajouter} et ne se réécrit
 * jamais; seule la purge des jours échus l'efface.
 */
@Entity
@Immutable
@Table(name = "position_de_route_executee")
@IdClass(PositionDeRouteExecuteeJpa.Cle.class)
public class PositionDeRouteExecuteeJpa {

    /** Décimales de {@code latitude} et {@code longitude} ({@code numeric(8, 5)}). */
    static final int DECIMALES = 5;

    @Id
    @Column(name = "etablissement", length = 32)
    private String etablissement;

    @Id
    @Column(name = "intervenant", length = 128)
    private String intervenant;

    @Id
    @Column(name = "relevee_a")
    private Instant releveeA;

    @Column(name = "jour", nullable = false)
    private LocalDate jour;

    @Column(name = "latitude", precision = 8, scale = DECIMALES, nullable = false)
    private BigDecimal latitude;

    @Column(name = "longitude", precision = 8, scale = DECIMALES, nullable = false)
    private BigDecimal longitude;

    protected PositionDeRouteExecuteeJpa() {
    }

    /** La position telle que la colonne la garde. */
    static TracesExecuteesRepository.Releve releve(PositionDeTrace position) {
        return new TracesExecuteesRepository.Releve(position.releveeA(), enBase(position.point().latitude()),
                enBase(position.point().longitude()));
    }

    /** Un degré tel que la colonne le garde : arrondi au cent-millième, comme la base l'arrondirait. */
    private static BigDecimal enBase(double degres) {
        return BigDecimal.valueOf(degres).setScale(DECIMALES, RoundingMode.HALF_UP);
    }

    PositionDeTrace versDomaine() {
        return new PositionDeTrace(releveeA, new Coordonnees(latitude.doubleValue(), longitude.doubleValue()));
    }

    /** Clé composite : l'établissement, l'intervenant et l'instant du relevé. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private String etablissement;
        private String intervenant;
        private Instant releveeA;

        public Cle() {
        }

        public Cle(String etablissement, String intervenant, Instant releveeA) {
            this.etablissement = etablissement;
            this.intervenant = intervenant;
            this.releveeA = releveeA;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(etablissement, cle.etablissement)
                    && Objects.equals(intervenant, cle.intervenant) && Objects.equals(releveeA, cle.releveeA);
        }

        @Override
        public int hashCode() {
            return Objects.hash(etablissement, intervenant, releveeA);
        }
    }
}
