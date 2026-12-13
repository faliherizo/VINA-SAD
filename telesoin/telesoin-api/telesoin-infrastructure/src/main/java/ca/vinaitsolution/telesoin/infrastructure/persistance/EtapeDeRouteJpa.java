package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Une étape planifiée d'une route, à son rang (critère 6.3; Liquibase 106), en ajout seul avec sa version :
 * l'intervention, l'arrivée et le départ prévus, le trajet qui y mène.
 */
@Entity
@Immutable
@Table(name = "etape_de_route")
@IdClass(EtapeDeRouteJpa.Cle.class)
public class EtapeDeRouteJpa extends EntiteAIdentifiantAttribue<EtapeDeRouteJpa.Cle> {

    @Id
    @Column(name = "version_id")
    private UUID version;

    @Id
    @Column(name = "intervenant", length = 128)
    private String intervenant;

    @Id
    @Column(name = "rang")
    private int rang;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrence;

    @Column(name = "arrivee", nullable = false)
    private Instant arrivee;

    @Column(name = "depart", nullable = false)
    private Instant depart;

    @Column(name = "trajet_secondes", nullable = false)
    private long trajetSecondes;

    @Column(name = "distance_metres", nullable = false)
    private long distanceMetres;

    protected EtapeDeRouteJpa() {
    }

    static EtapeDeRouteJpa de(RouteDUneVersion route, int rang, PlanDeRoutes.Etape etape) {
        EtapeDeRouteJpa ligne = new EtapeDeRouteJpa();
        ligne.version = route.version();
        ligne.intervenant = route.intervenant();
        ligne.rang = rang;
        ligne.etablissement = route.etablissement();
        ligne.occurrence = etape.occurrence();
        ligne.arrivee = etape.arrivee();
        ligne.depart = etape.depart();
        ligne.trajetSecondes = etape.trajetSecondes();
        ligne.distanceMetres = etape.distanceMetres();
        return ligne;
    }

    UUID version() {
        return version;
    }

    String intervenant() {
        return intervenant;
    }

    PlanDeRoutes.Etape versDomaine() {
        return new PlanDeRoutes.Etape(occurrence, arrivee, depart, trajetSecondes, distanceMetres);
    }

    @Override
    public Cle getId() {
        return new Cle(version, intervenant, rang);
    }

    /** La route d'un intervenant dans une version, dans son établissement : ce que ses lignes ont en commun. */
    record RouteDUneVersion(UUID version, String etablissement, String intervenant) {
    }

    /** Clé composite : la version, l'intervenant et le rang de l'étape dans sa route. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID version;
        private String intervenant;
        private int rang;

        public Cle() {
        }

        public Cle(UUID version, String intervenant, int rang) {
            this.version = version;
            this.intervenant = intervenant;
            this.rang = rang;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(version, cle.version)
                    && Objects.equals(intervenant, cle.intervenant) && rang == cle.rang;
        }

        @Override
        public int hashCode() {
            return Objects.hash(version, intervenant, rang);
        }
    }
}
