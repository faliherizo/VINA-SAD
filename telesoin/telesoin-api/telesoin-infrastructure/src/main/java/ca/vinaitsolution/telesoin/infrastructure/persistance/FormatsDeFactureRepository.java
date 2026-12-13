package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des versions des formats d'import des factures, consommé par {@link DepotFormatsDeFactureJpa}. */
public interface FormatsDeFactureRepository extends JpaRepository<FormatDeFactureJpa, UUID> {

    List<FormatDeFactureJpa> findByEtablissementOrderByCreeLeAscNumeroAsc(String etablissement);
}
