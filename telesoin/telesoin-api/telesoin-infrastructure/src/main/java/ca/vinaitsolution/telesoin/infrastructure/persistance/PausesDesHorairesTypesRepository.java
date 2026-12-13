package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des pauses des quarts d'horaire type, consommé par {@link DepotHorairesTypesJpa} seul. */
public interface PausesDesHorairesTypesRepository extends JpaRepository<PauseDHoraireTypeJpa, UUID> {

    /** Les pauses des quarts des versions de ces intervenants, par quart et par rang, en une requête. */
    @Query("""
            select p from PauseDHoraireTypeJpa p
             where p.etablissement = :etablissement and p.quart in (
                   select q.identifiant from QuartDHoraireTypeJpa q, HoraireTypeJpa h
                    where h.identifiant = q.horaire and h.etablissement = :etablissement
                      and h.intervenant in :intervenants)
             order by p.quart, p.rang
            """)
    List<PauseDHoraireTypeJpa> desIntervenants(@Param("etablissement") String etablissement,
                                               @Param("intervenants") Collection<String> intervenants);
}
