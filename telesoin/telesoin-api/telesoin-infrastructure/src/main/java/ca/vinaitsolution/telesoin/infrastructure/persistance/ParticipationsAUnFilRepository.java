package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des participations aux fils d'échanges, consommé par {@link DepotEchangesJpa} seul. */
public interface ParticipationsAUnFilRepository extends JpaRepository<ParticipationAUnFilJpa, UUID> {

    /** Une participation et l'instant de sa fin, si elle est close. */
    record ParticipationLue(ParticipationAUnFilJpa participation, Instant jusqua) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.ParticipationsAUnFilRepository$ParticipationLue(
                       p, f.jusqua)
              from ParticipationAUnFilJpa p left join FinDeParticipationAUnFilJpa f on f.participation = p.identifiant
             where p.etablissement = :etablissement and p.fil in :fils
             order by p.depuis, p.identifiant
            """)
    List<ParticipationLue> desFils(@Param("etablissement") String etablissement, @Param("fils") Collection<UUID> fils);
}
