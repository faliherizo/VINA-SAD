package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data du registre des dossiers archivés, consommé par {@link DepotArchivesJpa} et, pour le paquet d'un
 * résultat d'épuration, par {@link DepotEpurationsJpa}.
 */
public interface ArchivesRepository extends JpaRepository<DossierArchiveJpa, UUID> {

    Optional<DossierArchiveJpa> findByEtablissementAndUsagerId(String etablissement, UUID usager);

    List<DossierArchiveJpa> findByEtablissementOrderByArchiveLeDescIdentifiantAsc(String etablissement);

    boolean existsByEtablissementAndUsagerId(String etablissement, UUID usager);

    /** Le paquet archivé sous ce rang d'une proposition d'épuration (ADR-0092). */
    Optional<DossierArchiveJpa> findByEtablissementAndPropositionAndRang(String etablissement, UUID proposition,
                                                                         int rang);

    @Query("select a.usagerId from DossierArchiveJpa a where a.etablissement = :etablissement")
    List<UUID> usagersArchives(@Param("etablissement") String etablissement);
}
