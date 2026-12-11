package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data de l'historique des demandes, en ajout seul, consommé par {@link DepotDemandesJpa} seul. */
public interface EvenementsDeDemandeRepository extends JpaRepository<EvenementDeDemandeJpa, UUID> {

    List<EvenementDeDemandeJpa> findByEtablissementAndDemandeIdOrderByRangAsc(String etablissement, UUID demande);

    @Query("select e.identifiant from EvenementDeDemandeJpa e where e.demandeId = :demande")
    List<UUID> identifiantsDe(@Param("demande") UUID demande);

    @Query("select coalesce(max(e.rang), 0) from EvenementDeDemandeJpa e where e.demandeId = :demande")
    int dernierRangDe(@Param("demande") UUID demande);
}
