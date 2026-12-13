package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des secteurs des horaires types, consommé par {@link DepotHorairesTypesJpa} seul. */
public interface SecteursDesHorairesTypesRepository extends JpaRepository<SecteurDHoraireTypeJpa, UUID> {

    /** Les secteurs des versions de ces intervenants, par code de territoire, en une requête. */
    @Query("""
            select s from SecteurDHoraireTypeJpa s
             where s.etablissement = :etablissement and s.horaire in (
                   select h.identifiant from HoraireTypeJpa h
                    where h.etablissement = :etablissement and h.intervenant in :intervenants)
             order by s.territoire
            """)
    List<SecteurDHoraireTypeJpa> desIntervenants(@Param("etablissement") String etablissement,
                                                 @Param("intervenants") Collection<String> intervenants);
}
