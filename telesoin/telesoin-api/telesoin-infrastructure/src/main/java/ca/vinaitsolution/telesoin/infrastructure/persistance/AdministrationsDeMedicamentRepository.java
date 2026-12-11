package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des administrations de médicaments, consommé par {@link DepotAdministrationsDeMedicamentJpa}. */
public interface AdministrationsDeMedicamentRepository extends JpaRepository<AdministrationDeMedicamentJpa, UUID> {

    List<AdministrationDeMedicamentJpa> findByEtablissementAndUsagerIdOrderByConsigneeLeAscIdentifiantAsc(
            String etablissement, UUID usager);
}
