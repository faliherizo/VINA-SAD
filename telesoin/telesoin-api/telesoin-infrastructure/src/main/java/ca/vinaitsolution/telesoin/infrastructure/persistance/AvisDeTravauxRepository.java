package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.travaux.NatureDeLAvis;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data du registre des avis de travaux, en ajout seul, consommé par {@link RegistreDesAvisDeTravauxJpa}. */
public interface AvisDeTravauxRepository extends JpaRepository<AvisDeTravauxJpa, AvisDeTravauxJpa.Cle> {

    List<AvisDeTravauxJpa> findByFenetreOrderByNatureAscRangAsc(UUID fenetre);

    @Query("select coalesce(max(a.rang), 0) from AvisDeTravauxJpa a where a.fenetre = :fenetre and a.nature = :nature")
    int dernierRang(@Param("fenetre") UUID fenetre, @Param("nature") NatureDeLAvis nature);
}
