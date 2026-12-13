package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des occurrences d'intervention, consommé par {@link DepotInterventionsPlanifieesJpa} seul. */
public interface OccurrencesDInterventionRepository extends JpaRepository<OccurrenceDInterventionJpa, UUID> {

    Optional<OccurrenceDInterventionJpa> findByEtablissementAndIdentifiant(String etablissement, UUID identifiant);

    List<OccurrenceDInterventionJpa> findByEtablissementAndInterventionOrderByDebutAscIdentifiantAsc(
            String etablissement, UUID intervention);

    List<OccurrenceDInterventionJpa> findByEtablissementAndUsagerOrderByDebutAscIdentifiantAsc(String etablissement,
                                                                                              UUID usager);

    /** Les occurrences de l'équipe qui touchent la période, annulées comprises. */
    @Query("""
            select o from OccurrenceDInterventionJpa o
             where o.etablissement = :etablissement and o.equipe = :equipe and o.debut < :fin and o.fin > :debut
             order by o.debut, o.identifiant
            """)
    List<OccurrenceDInterventionJpa> deLEquipe(@Param("etablissement") String etablissement,
                                               @Param("equipe") UUID equipe, @Param("debut") Instant debut,
                                               @Param("fin") Instant fin);

    /**
     * Les occurrences qui touchent la période et auxquelles l'un de ces intervenants participe encore : un participant
     * remplacé n'y participe plus (ADR-0044), son agenda ne montre plus l'occurrence.
     */
    @Query("""
            select o from OccurrenceDInterventionJpa o
             where o.etablissement = :etablissement and o.debut < :fin and o.fin > :debut
               and o.identifiant in (
                   select p.occurrence from ParticipantDOccurrenceJpa p
                    where p.etablissement = :etablissement and p.intervenant in :intervenants
                      and not exists (select 1 from RetraitDeParticipantJpa r
                                       where r.occurrence = p.occurrence and r.intervenant = p.intervenant))
             order by o.debut, o.identifiant
            """)
    List<OccurrenceDInterventionJpa> deParticipants(@Param("etablissement") String etablissement,
                                                    @Param("intervenants") Collection<String> intervenants,
                                                    @Param("debut") Instant debut, @Param("fin") Instant fin);
}
