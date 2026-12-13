package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Le retour d'une route au point d'arrivée de son intervenant (Liquibase 106), avec le tracé gardé à la planification
 * (ADR-0104, Liquibase 144), en ajout seul avec sa version. Une route existe dans sa version par cette ligne, même
 * sans étape.
 */
@Entity
@Immutable
@Table(name = "retour_de_route")
@IdClass(RetourDeRouteJpa.Cle.class)
public class RetourDeRouteJpa extends EntiteAIdentifiantAttribue<RetourDeRouteJpa.Cle> {

    @Id
    @Column(name = "version_id")
    private UUID version;

    @Id
    @Column(name = "intervenant", length = 128)
    private String intervenant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "retour_secondes", nullable = false)
    private long retourSecondes;

    @Column(name = "retour_metres", nullable = false)
    private long retourMetres;

    @Column(name = "trace")
    private String trace;

    @Column(name = "passages")
    private String passages;

    protected RetourDeRouteJpa() {
    }

    static RetourDeRouteJpa de(UUID version, String etablissement, PlanDeRoutes.Route route) {
        RetourDeRouteJpa ligne = new RetourDeRouteJpa();
        ligne.version = version;
        ligne.intervenant = route.intervenant();
        ligne.etablissement = etablissement;
        ligne.retourSecondes = route.retourSecondes();
        ligne.retourMetres = route.retourMetres();
        ligne.trace = route.trace().map(TraceDeRoute::polyligne).orElse(null);
        ligne.passages = route.trace().map(TraceDeRoute::passagesEncodes).orElse(null);
        return ligne;
    }

    UUID version() {
        return version;
    }

    String intervenant() {
        return intervenant;
    }

    /**
     * La route, ses étapes dans l'ordre et son tracé : celui gardé avec la version (ADR-0104), à défaut celui que la
     * reprise a reconstitué après coup (ADR-0144).
     */
    PlanDeRoutes.Route versDomaine(List<PlanDeRoutes.Etape> etapes, Optional<TraceDeRoute> reconstitue) {
        Optional<TraceDeRoute> garde = Optional.ofNullable(trace).map(polyligne -> TraceDeRoute.relu(polyligne,
                passages));
        return new PlanDeRoutes.Route(intervenant, etapes, retourSecondes, retourMetres,
                garde.isPresent() ? garde : reconstitue);
    }

    @Override
    public Cle getId() {
        return new Cle(version, intervenant);
    }

    /** Clé composite : la version et l'intervenant de la route. */
    public static class Cle implements Serializable {

        private static final long serialVersionUID = 1L;

        private UUID version;
        private String intervenant;

        public Cle() {
        }

        public Cle(UUID version, String intervenant) {
            this.version = version;
            this.intervenant = intervenant;
        }

        @Override
        public boolean equals(Object autre) {
            return autre instanceof Cle cle && Objects.equals(version, cle.version)
                    && Objects.equals(intervenant, cle.intervenant);
        }

        @Override
        public int hashCode() {
            return Objects.hash(version, intervenant);
        }
    }
}
