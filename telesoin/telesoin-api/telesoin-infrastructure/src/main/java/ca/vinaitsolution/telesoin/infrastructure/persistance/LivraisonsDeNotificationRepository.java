package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data du journal des livraisons, consommé par {@link BoiteDEnvoiJpa} et {@link RecusDeLivraisonJpa}. */
public interface LivraisonsDeNotificationRepository
        extends JpaRepository<LivraisonDeNotificationJpa, LivraisonDeNotificationJpa.Cle> {

    /** Le numéro de la dernière ligne du journal de l'envoi, 0 s'il n'en a aucune. */
    @Query("select coalesce(max(l.numero), 0) from LivraisonDeNotificationJpa l where l.envoi = :envoi")
    int dernierNumero(@Param("envoi") UUID envoi);
}
