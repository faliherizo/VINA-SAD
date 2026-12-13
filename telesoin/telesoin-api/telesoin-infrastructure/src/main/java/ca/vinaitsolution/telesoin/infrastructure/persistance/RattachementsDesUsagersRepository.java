package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des rattachements des usagers, consommé par {@link DepotRattachementsDesUsagersJpa} seul. */
public interface RattachementsDesUsagersRepository extends JpaRepository<RattachementDeLUsagerJpa, UUID> {

    /** Un territoire et le nombre de ses usagers : projection calculée par la base, non par les lignes chargées. */
    record UsagersDuTerritoire(String territoire, long usagers) {
    }

    /** Un territoire, un programme et le nombre de leurs usagers, calculé par la base. */
    record UsagersDuProgramme(String territoire, UUID programme, long usagers) {
    }

    Optional<RattachementDeLUsagerJpa> findByUsagerIdAndEtablissement(UUID usager, String etablissement);

    List<RattachementDeLUsagerJpa> findByEtablissementAndUsagerIdIn(String etablissement, Collection<UUID> usagers);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.RattachementsDesUsagersRepository$UsagersDuTerritoire(
                   r.territoire, count(r))
              from RattachementDeLUsagerJpa r
             where r.etablissement = :etablissement and r.territoire is not null
             group by r.territoire
            """)
    List<UsagersDuTerritoire> parTerritoire(@Param("etablissement") String etablissement);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.RattachementsDesUsagersRepository$UsagersDuProgramme(
                   r.territoire, p.programme, count(p))
              from ProgrammeDeLUsagerJpa p join RattachementDeLUsagerJpa r
                   on r.usagerId = p.usagerId and r.etablissement = p.etablissement
             where p.etablissement = :etablissement and r.territoire is not null
             group by r.territoire, p.programme
            """)
    List<UsagersDuProgramme> parTerritoireEtProgramme(@Param("etablissement") String etablissement);
}
