package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des déplacements des occurrences, consommé par {@link DeplacementsDesOccurrences} seul. */
public interface DeplacementsDesOccurrencesRepository extends JpaRepository<DeplacementDOccurrenceJpa, UUID> {

    List<DeplacementDOccurrenceJpa> findByEtablissementAndOccurrenceOrderByDeplaceAAscIdentifiantAsc(
            String etablissement, UUID occurrence);
}
