package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des versions de règles de signature, en ajout seul, consommé par {@link DepotReglesDeSignatureJpa}. */
public interface ReglesDeSignatureRepository extends JpaRepository<RegleDeSignatureJpa, UUID> {

    List<RegleDeSignatureJpa> findByEtablissementAndTypeDocumentAndDeclinaisonOrderByVersionAsc(String etablissement,
                                                                                                String typeDocument,
                                                                                                String declinaison);
}
