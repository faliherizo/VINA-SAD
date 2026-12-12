package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des retraits de gabarits de notes, en ajout seul, consommé par {@link DepotRetraitsDeGabaritsJpa}. */
public interface RetraitsDeGabaritsDeNotesRepository extends JpaRepository<RetraitDeGabaritDeNoteJpa, UUID> {

    List<RetraitDeGabaritDeNoteJpa> findByEtablissementOrderByCodeAscVersionAsc(String etablissement);

    List<RetraitDeGabaritDeNoteJpa> findByEtablissementAndCodeOrderByVersionAsc(String etablissement, String code);
}
