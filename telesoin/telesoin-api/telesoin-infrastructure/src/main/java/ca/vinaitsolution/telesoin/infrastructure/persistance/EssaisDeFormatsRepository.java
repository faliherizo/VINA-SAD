package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des essais des formats d'import des factures, consommé par {@link DepotFormatsDeFactureJpa}. */
public interface EssaisDeFormatsRepository extends JpaRepository<EssaiDeFormatJpa, UUID> {

    List<EssaiDeFormatJpa> findByEtablissementOrderByLeAsc(String etablissement);
}
