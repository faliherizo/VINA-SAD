package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data de l'historique des moteurs d'IA retenus, consommé par {@link DepotChoixDesMoteursIaJpa} seul. */
public interface ChoixDesMoteursIaRepository extends JpaRepository<ChoixDeMoteurIaJpa, ChoixDeMoteurIaJpa.Cle> {

    List<ChoixDeMoteurIaJpa> findByEtablissementOrderBySaisiAAscSystemeAsc(String etablissement);
}
