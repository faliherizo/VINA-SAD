package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des fournisseurs d'identité citoyenne, consommé par {@link DepotFederationsCitoyennesJpa} seul. */
public interface FederationsCitoyennesRepository extends JpaRepository<FederationCitoyenneJpa, String> {

    List<FederationCitoyenneJpa> findByActiveTrueOrderByEtablissementAsc();
}
