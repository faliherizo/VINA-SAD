package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des preuves des paquets de données, consommé par {@link DepotPaquetsDeDonneesJpa} seul. */
public interface PaquetsDeDonneesRepository extends JpaRepository<PaquetDeDonneesJpa, UUID> {

    List<PaquetDeDonneesJpa> findByEtablissementOrderByProduitADesc(String etablissement);
}
