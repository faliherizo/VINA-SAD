package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des versions publiées des rôles, consommé par {@link HistoriqueDesRolesJpa} seul. */
public interface VersionsDeRolesRepository extends JpaRepository<VersionDeRoleJpa, VersionDeRoleJpa.Cle> {

    List<VersionDeRoleJpa> findByEtablissementOrderByRoleAscVersionAsc(String etablissement);

    List<VersionDeRoleJpa> findByEtablissementAndRoleOrderByVersionAsc(String etablissement, UUID role);
}
