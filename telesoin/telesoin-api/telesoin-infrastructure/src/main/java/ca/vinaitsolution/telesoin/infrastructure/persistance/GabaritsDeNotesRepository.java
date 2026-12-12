package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des versions des gabarits de notes, en ajout seul, consommé par {@link DepotNotesProgressivesJpa}
 * et, pour leur libellé, par {@link BrouillonsATerminerJpa}.
 */
public interface GabaritsDeNotesRepository extends JpaRepository<GabaritDeNoteJpa, UUID> {

    /** La version la plus haute de chaque gabarit de l'établissement, rangée par libellé puis par code. */
    @Query("""
            select g from GabaritDeNoteJpa g
             where g.etablissement = :etablissement
               and g.version = (select max(d.version) from GabaritDeNoteJpa d
                                 where d.etablissement = g.etablissement and d.code = g.code)
             order by g.libelle, g.code
            """)
    List<GabaritDeNoteJpa> enVigueur(@Param("etablissement") String etablissement);

    Optional<GabaritDeNoteJpa> findFirstByEtablissementAndCodeOrderByVersionDesc(String etablissement, String code);

    List<GabaritDeNoteJpa> findByEtablissementAndCodeOrderByVersionDesc(String etablissement, String code);
}
