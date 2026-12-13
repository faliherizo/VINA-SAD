package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des fiches du dictionnaire, consommé par {@link DepotDictionnaireJpa} seul. */
public interface EntreesDuDictionnaireRepository extends JpaRepository<EntreeDuDictionnaireJpa, UUID> {

    /** Par référentiel; l'identifiant, sous sa forme textuelle, départage à l'identique sur les deux SGBD. */
    @Query("""
            select e from EntreeDuDictionnaireJpa e where e.etablissement = :etablissement
            order by e.typeReferentiel, cast(e.identifiant as String)
            """)
    List<EntreeDuDictionnaireJpa> deLEtablissement(@Param("etablissement") String etablissement);

    Optional<EntreeDuDictionnaireJpa> findByEtablissementAndValeurId(String etablissement, UUID valeurId);

    Optional<EntreeDuDictionnaireJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);
}
