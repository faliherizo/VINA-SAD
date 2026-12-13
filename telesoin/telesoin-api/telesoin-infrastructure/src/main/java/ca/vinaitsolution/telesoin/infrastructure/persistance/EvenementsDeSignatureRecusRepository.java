package ca.vinaitsolution.telesoin.infrastructure.persistance;

import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data du journal des événements de signature reçus, en ajout seul, consommé par {@link DepotEvenementsDeSignatureJpa}. */
public interface EvenementsDeSignatureRecusRepository
        extends JpaRepository<EvenementDeSignatureRecuJpa, EvenementDeSignatureRecuJpa.Cle> {
}
