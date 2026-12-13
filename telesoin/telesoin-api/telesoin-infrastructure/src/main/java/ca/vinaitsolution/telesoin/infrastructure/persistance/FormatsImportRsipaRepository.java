package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des versions du format d'import du RSIPA, consommé par {@link DepotFormatsRsipaJpa} seul. */
public interface FormatsImportRsipaRepository extends JpaRepository<FormatImportRsipaJpa, FormatImportRsipaJpa.Cle> {

    List<FormatImportRsipaJpa> findByEtablissementOrderByVersionAsc(String etablissement);
}
