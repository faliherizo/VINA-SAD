package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des en-têtes de services rendus, consommé par {@link DepotServicesRendusJpa} seul. */
public interface ServicesRendusRepository extends JpaRepository<ServiceRenduJpa, UUID> {

    List<ServiceRenduJpa> findByEtablissementAndIdentifiant(String etablissement, UUID identifiant);

    List<ServiceRenduJpa> findByEtablissementAndOccurrenceIdInOrderByIdentifiantAsc(String etablissement,
                                                                                    Collection<UUID> occurrences);

    List<ServiceRenduJpa> findByEtablissementAndUsagerIdOrderByIdentifiantAsc(String etablissement, UUID usager);

    /** Les services rendus dont une correction n'a pas encore de décision. */
    @Query("""
            select s from ServiceRenduJpa s
             where s.etablissement = :etablissement and s.identifiant in (
                   select v.serviceRenduId from VersionDuServiceRenduJpa v
                    where v.etablissement = :etablissement and v.numero > 1
                      and not exists (select d from DecisionSurCorrectionJpa d where d.versionId = v.identifiant))
             order by s.identifiant
            """)
    List<ServiceRenduJpa> aCorrectionEnAttente(@Param("etablissement") String etablissement);
}
