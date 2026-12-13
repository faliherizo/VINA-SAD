package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des conflits acceptés aux déplacements, consommé par {@link DeplacementsDesOccurrences} seul. */
public interface ConflitsAcceptesAuDeplacementRepository extends JpaRepository<ConflitAccepteAuDeplacementJpa, UUID> {

    /** Les conflits acceptés par les déplacements de cette occurrence, dans l'ordre du contrôle. */
    @Query("""
            select c from ConflitAccepteAuDeplacementJpa c
              join DeplacementDOccurrenceJpa d on d.identifiant = c.deplacement and d.etablissement = c.etablissement
             where c.etablissement = :etablissement and d.occurrence = :occurrence
             order by c.rang
            """)
    List<ConflitAccepteAuDeplacementJpa> deLOccurrence(@Param("etablissement") String etablissement,
                                                       @Param("occurrence") UUID occurrence);
}
