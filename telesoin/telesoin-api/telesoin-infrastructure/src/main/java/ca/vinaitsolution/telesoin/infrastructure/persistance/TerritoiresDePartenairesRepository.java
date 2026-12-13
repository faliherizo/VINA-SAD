package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des territoires desservis selon les versions des fiches de partenaires, consommé par
 * {@link FichesDesPartenaires} seul.
 */
public interface TerritoiresDePartenairesRepository extends JpaRepository<TerritoireDePartenaireJpa, UUID> {

    /** Les territoires des versions de l'établissement, ou de ce seul partenaire s'il est nommé. */
    @Query("""
            select l from TerritoireDePartenaireJpa l
             where l.etablissement = :etablissement and l.version in (
                   select v.identifiant from VersionDePartenaireJpa v
                    where v.etablissement = :etablissement and (:partenaire is null or v.partenaire = :partenaire))
            """)
    List<TerritoireDePartenaireJpa> desVersions(@Param("etablissement") String etablissement,
                                                @Param("partenaire") UUID partenaire);
}
