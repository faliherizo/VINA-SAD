package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des versions des fiches de partenaires, consommé par {@link FichesDesPartenaires} seul. */
public interface VersionsDePartenairesRepository extends JpaRepository<VersionDePartenaireJpa, UUID> {

    boolean existsByPartenaireAndNumero(UUID partenaire, int numero);

    List<VersionDePartenaireJpa> findByEtablissementOrderByPartenaireAscNumeroAsc(String etablissement);

    List<VersionDePartenaireJpa> findByEtablissementAndPartenaireOrderByNumeroAsc(String etablissement,
                                                                                  UUID partenaire);
}
