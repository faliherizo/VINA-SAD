package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data du registre des instructions de destruction, consommé par {@link DepotDestructionsJpa} seul. */
public interface InstructionsDeDestructionRepository extends JpaRepository<InstructionDeDestructionJpa, UUID> {

    List<InstructionDeDestructionJpa> findByEtablissementOrderByConsigneeADescIdentifiantAsc(String etablissement);

    /** Toutes les instructions, de tous les établissements que la connexion voit : la vue de l'exploitation. */
    List<InstructionDeDestructionJpa> findAllByOrderByConsigneeADescIdentifiantAsc();

    Optional<InstructionDeDestructionJpa> findByEtablissementAndIdentifiant(String etablissement, UUID identifiant);
}
