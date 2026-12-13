package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data du registre des attributions de rôles, consommé par {@link HistoriqueDesRolesJpa} seul. */
public interface MouvementsDAttributionDeRolesRepository extends JpaRepository<MouvementDAttributionDeRoleJpa, UUID> {

    List<MouvementDAttributionDeRoleJpa> findByEtablissementAndRoleOrderBySigneAAscIdentifiantAsc(String etablissement,
                                                                                                 UUID role);
}
