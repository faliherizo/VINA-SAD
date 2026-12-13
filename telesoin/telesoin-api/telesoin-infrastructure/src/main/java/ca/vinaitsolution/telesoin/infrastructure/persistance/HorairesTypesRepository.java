package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des versions d'horaire type, consommé par {@link DepotHorairesTypesJpa} seul. */
public interface HorairesTypesRepository extends JpaRepository<HoraireTypeJpa, UUID> {

    List<HoraireTypeJpa> findByEtablissementAndIntervenantInOrderByIntervenantAscVersionAsc(String etablissement,
                                                                                           Collection<String> intervenants);
}
