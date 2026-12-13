package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des accès de soutien, consommé par {@link DepotAccesDeSoutienJpa} seul. Le plus récent d'abord;
 * deux demandes du même instant se départagent par la forme textuelle de leur identifiant, dont l'ordre est le même sur
 * les deux SGBD (SQL Server range un {@code uniqueidentifier} dans un ordre d'octets qui lui est propre).
 */
public interface AccesDeSoutienRepository extends JpaRepository<AccesDeSoutienJpa, UUID> {

    @Query("""
            select a from AccesDeSoutienJpa a where a.etablissement = :etablissement
            order by a.demandeLe desc, cast(a.identifiant as String)
            """)
    List<AccesDeSoutienJpa> deLEtablissement(@Param("etablissement") String etablissement);

    @Query("select a from AccesDeSoutienJpa a order by a.demandeLe desc, cast(a.identifiant as String)")
    List<AccesDeSoutienJpa> tous();
}
