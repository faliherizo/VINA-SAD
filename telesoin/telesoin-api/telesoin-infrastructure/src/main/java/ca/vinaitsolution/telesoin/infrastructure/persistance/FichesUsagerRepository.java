package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des en-têtes de fiches d'usagers, consommé par {@link DepotFichesUsagerJpa}. */
public interface FichesUsagerRepository extends JpaRepository<FicheUsagerJpa, UUID> {

    Optional<FicheUsagerJpa> findByUsagerIdAndEtablissement(UUID usager, String etablissement);

    List<FicheUsagerJpa> findByEtablissementAndUsagerIdIn(String etablissement, Collection<UUID> usagers);

    @Query("select f.usagerId from FicheUsagerJpa f where f.etablissement = :etablissement and f.numeroDossier = :numero")
    List<UUID> porteursDuNumero(@Param("etablissement") String etablissement, @Param("numero") String numero);
}
