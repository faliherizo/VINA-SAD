package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des versions des fiches d'usagers, en ajout seul, consommé par {@link DepotHistoriqueDeLaFicheJpa}. */
public interface VersionsDesFichesRepository extends JpaRepository<VersionDeLaFicheJpa, UUID> {

    /** Le numéro de la dernière version de la fiche de cet usager; 0 s'il n'en a aucune. */
    @Query("select coalesce(max(v.numero), 0) from VersionDeLaFicheJpa v where v.usagerId = :usager")
    int dernierNumero(@Param("usager") UUID usager);

    List<VersionDeLaFicheJpa> findByUsagerIdAndEtablissementOrderByNumeroDesc(UUID usager, String etablissement);
}
