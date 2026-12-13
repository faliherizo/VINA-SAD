package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des actes faits sous un accès de soutien, consommé par {@link RegistreDesActesDeSoutienJpa} seul. */
public interface ActesSousAccesDeSoutienRepository extends JpaRepository<ActeSousAccesDeSoutienJpa, UUID> {

    /** Le plus récent d'abord; deux actes du même instant se départagent par la forme textuelle de l'identifiant. */
    @Query("""
            select a from ActeSousAccesDeSoutienJpa a where a.etablissement = :etablissement and a.acces = :acces
            order by a.survenuLe desc, cast(a.identifiant as String)
            """)
    List<ActeSousAccesDeSoutienJpa> de(@Param("etablissement") String etablissement, @Param("acces") UUID acces);
}
