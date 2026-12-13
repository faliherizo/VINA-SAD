package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des milieux de vie déclarés, en ajout seul, consommé par {@link DepotMilieuxDeVieJpa}. */
public interface MilieuxDeVieRepository extends JpaRepository<MilieuDeVieJpa, UUID> {

    List<MilieuDeVieJpa> findByEtablissementAndUsagerIdOrderByDepuisAscDeclareLeAscIdentifiantAsc(String etablissement,
                                                                                                  UUID usager);
}
