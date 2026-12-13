package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des déclarations de consentement, en ajout seul, consommé par {@link DepotDeclarationsDeConsentementJpa}. */
public interface DeclarationsDeConsentementRepository extends JpaRepository<DeclarationDeConsentementJpa, UUID> {

    List<DeclarationDeConsentementJpa> findByEtablissementAndUsagerIdOrderByFinaliteAscRangAsc(String etablissement,
                                                                                               UUID usager);
}
