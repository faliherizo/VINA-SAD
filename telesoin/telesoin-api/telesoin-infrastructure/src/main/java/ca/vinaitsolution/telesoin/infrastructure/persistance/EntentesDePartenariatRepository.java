package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des ententes avec les partenaires, consommé par {@link EntentesDesPartenaires} seul. */
public interface EntentesDePartenariatRepository extends JpaRepository<EntenteDePartenariatJpa, UUID> {

    List<EntenteDePartenariatJpa> findByEtablissementAndPartenaireOrderByDebutDescInscriteLeDesc(String etablissement,
                                                                                                UUID partenaire);
}
