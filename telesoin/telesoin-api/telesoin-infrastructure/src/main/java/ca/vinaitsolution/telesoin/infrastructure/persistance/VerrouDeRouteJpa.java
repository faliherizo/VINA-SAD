package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.hibernate.annotations.Immutable;

/**
 * Un verrou du répartiteur sur une intervention, chez un intervenant (critère 6.2; Liquibase 106), en ajout seul : le
 * plus récent fait foi, et un verrou sans intervenant libère l'intervention.
 */
@Entity
@Immutable
@Table(name = "verrou_de_route")
public class VerrouDeRouteJpa extends EntiteAIdentifiantAttribue<UUID> {

    @Id
    @Column(name = "identifiant")
    private UUID identifiant;

    @Column(name = "etablissement", length = 32, nullable = false)
    private String etablissement;

    @Column(name = "occurrence_id", nullable = false)
    private UUID occurrence;

    @Column(name = "intervenant", length = 128)
    private String intervenant;

    @Column(name = "par", length = 128, nullable = false)
    private String par;

    @Column(name = "le", nullable = false)
    private Instant le;

    protected VerrouDeRouteJpa() {
    }

    /** Le verrou posé (ou levé, intervenant absent) sur cette occurrence, par qui et quand. */
    static VerrouDeRouteJpa de(UUID identifiant, String etablissement, UUID occurrence, Optional<String> intervenant,
                               Pose pose) {
        VerrouDeRouteJpa ligne = new VerrouDeRouteJpa();
        ligne.identifiant = identifiant;
        ligne.etablissement = etablissement;
        ligne.occurrence = occurrence;
        ligne.intervenant = intervenant.orElse(null);
        ligne.par = pose.par();
        ligne.le = pose.le();
        return ligne;
    }

    UUID occurrence() {
        return occurrence;
    }

    Optional<String> intervenant() {
        return Optional.ofNullable(intervenant);
    }

    @Override
    public UUID getId() {
        return identifiant;
    }

    /** Qui pose le verrou, et quand. */
    record Pose(String par, Instant le) {
    }
}
