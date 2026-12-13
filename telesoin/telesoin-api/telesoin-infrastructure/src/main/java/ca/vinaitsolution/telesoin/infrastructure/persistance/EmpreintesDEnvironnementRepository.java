package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data de l'empreinte d'environnement, consommé par {@link DepotEmpreinteDEnvironnementJpa} seul : la
 * lecture de la ligne, et son estampillage tant qu'elle attend.
 */
public interface EmpreintesDEnvironnementRepository extends Repository<EmpreinteDEnvironnementJpa, Boolean> {

    List<EmpreinteDEnvironnementJpa> findAll();

    /**
     * Estampille la ligne si elle attend encore sa nature, en une seule instruction : une empreinte inscrite n'est
     * jamais réécrite, et de deux instances qui estampillent ensemble, seule la première écrit.
     *
     * @return 1 si la ligne est estampillée, 0 si elle l'était déjà
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update EmpreinteDEnvironnementJpa e
               set e.nature = :nature, e.identifiant = :identifiant, e.estampilleeLe = :le, e.origine = :origine
             where e.nature is null
            """)
    int estampiller(@Param("nature") String nature, @Param("identifiant") UUID identifiant, @Param("le") Instant le,
                    @Param("origine") String origine);
}
