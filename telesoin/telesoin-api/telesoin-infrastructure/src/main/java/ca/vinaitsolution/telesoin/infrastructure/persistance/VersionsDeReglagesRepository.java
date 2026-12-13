package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des versions publiées des réglages, consommé par {@link HistoriqueDesReglagesJpa} seul. */
public interface VersionsDeReglagesRepository extends JpaRepository<VersionDeReglagesJpa, VersionDeReglagesJpa.Cle> {

    List<VersionDeReglagesJpa> findByEtablissementAndModuleOrderByVersionAsc(String etablissement, String module);
}
