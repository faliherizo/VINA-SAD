package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des fenêtres de travaux, consommé par {@link DepotFenetresDeTravauxJpa} seul. */
public interface FenetresDeTravauxRepository extends JpaRepository<FenetreDeTravauxJpa, UUID> {

    List<FenetreDeTravauxJpa> findAllByOrderByDebutDescIdentifiantAsc();

    /**
     * Inscrit l'annulation si la fenêtre ne l'est pas encore, en une seule instruction : une seconde annulation ne
     * réécrit pas la première.
     */
    @Modifying
    @Query("""
            update FenetreDeTravauxJpa f set f.annuleePar = :par, f.annuleeA = :a
             where f.identifiant = :fenetre and f.annuleeA is null
            """)
    int annuler(@Param("fenetre") UUID fenetre, @Param("par") String par, @Param("a") Instant a);
}
