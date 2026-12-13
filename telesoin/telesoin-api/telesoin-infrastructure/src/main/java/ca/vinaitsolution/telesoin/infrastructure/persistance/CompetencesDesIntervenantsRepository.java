package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des compétences des intervenants, consommé par {@link DepotCompetencesDesIntervenantsJpa} seul. */
public interface CompetencesDesIntervenantsRepository extends JpaRepository<CompetenceDIntervenantJpa, UUID> {

    Optional<CompetenceDIntervenantJpa> findByEtablissementAndIntervenantAndCompetence(String etablissement,
                                                                                      String intervenant,
                                                                                      UUID competence);

    List<CompetenceDIntervenantJpa> findByEtablissementAndIntervenantOrderByAttribueeAAscCompetenceAsc(
            String etablissement, String intervenant);

    List<CompetenceDIntervenantJpa> findByEtablissementAndIntervenantInOrderByAttribueeAAscCompetenceAsc(
            String etablissement, Collection<String> intervenants);

    List<CompetenceDIntervenantJpa> findByEtablissementAndValideJusquauLessThanEqualOrderByValideJusquauAscIntervenantAsc(
            String etablissement, LocalDate limite);
}
