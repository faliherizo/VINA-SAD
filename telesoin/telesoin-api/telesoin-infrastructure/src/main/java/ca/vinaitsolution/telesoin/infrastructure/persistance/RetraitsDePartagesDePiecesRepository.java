package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des retraits de partages de pièces, consommé par {@link DepotPartagesDePiecesJpa} seul. */
public interface RetraitsDePartagesDePiecesRepository extends JpaRepository<RetraitDePartageDePieceJpa, UUID> {
}
