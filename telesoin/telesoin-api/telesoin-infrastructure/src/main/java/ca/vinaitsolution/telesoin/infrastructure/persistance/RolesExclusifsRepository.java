package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Lecture étroite de l'attribut {@code exclusif} des rôles auprès de l'usager (critère 5.10, ADR-0004), consommée par
 * {@link DepotAttributionsDeCasJpa} seul : le caractère exclusif d'un rôle se lit dans sa valeur de référentiel, comme le
 * cas d'utilisation le lit.
 */
public interface RolesExclusifsRepository extends Repository<ValeurReferentielJpa, UUID> {

    /** Les rôles, parmi ceux-ci, dont l'attribut {@code exclusif} vaut {@code true}. */
    @Query("""
            select v.id from ValeurReferentielJpa v join v.attributs a
             where v.id in :roles and key(a) = 'exclusif' and lower(value(a)) = 'true'
            """)
    List<UUID> exclusifsParmi(@Param("roles") Collection<UUID> roles);
}
