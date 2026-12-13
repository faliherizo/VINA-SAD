package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Dépôt Spring Data des mises en vigueur des formats d'import des factures, consommé par
 * {@link DepotFormatsDeFactureJpa}.
 */
public interface MisesEnVigueurDeFormatsRepository extends JpaRepository<MiseEnVigueurDeFormatJpa, UUID> {

    List<MiseEnVigueurDeFormatJpa> findByEtablissementOrderByLeAscRangAsc(String etablissement);
}
