package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Lecture des appels tenus avec un usager, pour le suivi du réalisé, consommée par {@link AppelsDesOccurrencesJpa}
 * seul : une projection des sessions d'appel, sans leurs participants.
 */
public interface AppelsTenusRepository extends Repository<SessionAppelJpa, UUID> {

    /** Un appel tenu, tel que le suivi du réalisé le lit. */
    record AppelLu(UUID identifiant, UUID usager, Instant ouvertA, Instant demarreA, Instant termineA,
                   boolean avecVideo) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.AppelsTenusRepository$AppelLu(
                       s.identifiant, s.usagerId, s.ouvertA, s.demarreA, s.termineA, s.avecVideo)
              from SessionAppelJpa s
             where s.etablissement = :etablissement and s.usagerId = :usager and s.ouvertA >= :du and s.ouvertA < :au
             order by s.ouvertA, s.identifiant
            """)
    List<AppelLu> deLUsager(@Param("etablissement") String etablissement, @Param("usager") UUID usager,
                            @Param("du") Instant du, @Param("au") Instant au);
}
