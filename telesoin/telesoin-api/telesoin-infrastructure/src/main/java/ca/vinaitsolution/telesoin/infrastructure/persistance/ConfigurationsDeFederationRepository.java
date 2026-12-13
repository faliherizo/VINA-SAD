package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des fournisseurs d'identités des établissements, consommé par {@link DepotConfigurationsDeFederationJpa} seul. */
public interface ConfigurationsDeFederationRepository extends JpaRepository<ConfigurationDeFederationJpa, String> {

    List<ConfigurationDeFederationJpa> findByActiveTrueOrderByEtablissementAsc();
}
