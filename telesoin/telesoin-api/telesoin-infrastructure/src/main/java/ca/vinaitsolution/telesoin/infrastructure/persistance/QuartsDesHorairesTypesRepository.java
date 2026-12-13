package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des quarts des horaires types, consommé par {@link DepotHorairesTypesJpa} seul. */
public interface QuartsDesHorairesTypesRepository extends JpaRepository<QuartDHoraireTypeJpa, UUID> {

    /** Les quarts des versions de ces intervenants, par version et par rang, en une requête. */
    @Query("""
            select q from QuartDHoraireTypeJpa q
             where q.etablissement = :etablissement and q.horaire in (
                   select h.identifiant from HoraireTypeJpa h
                    where h.etablissement = :etablissement and h.intervenant in :intervenants)
             order by q.horaire, q.rang
            """)
    List<QuartDHoraireTypeJpa> desIntervenants(@Param("etablissement") String etablissement,
                                               @Param("intervenants") Collection<String> intervenants);
}
