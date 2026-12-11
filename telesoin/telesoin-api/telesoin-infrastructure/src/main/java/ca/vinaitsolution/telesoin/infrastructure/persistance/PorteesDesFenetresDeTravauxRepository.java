package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Dépôt Spring Data des portées des fenêtres de travaux, en ajout seul, consommé par {@link DepotFenetresDeTravauxJpa}
 * seul. Chaque lecture ne rend que les établissements visibles sous le cloisonnement de la session.
 */
public interface PorteesDesFenetresDeTravauxRepository
        extends JpaRepository<PorteeDeFenetreDeTravauxJpa, PorteeDeFenetreDeTravauxJpa.Cle> {

    List<PorteeDeFenetreDeTravauxJpa> findByFenetre(UUID fenetre);
}
