package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.clientexterne.ClientExterne;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des révocations des clients externes, consommé par {@link DepotClientsExternesJpa} seul. */
public interface RevocationsDeClientsExternesRepository extends JpaRepository<RevocationDeClientExterneJpa, UUID> {

    /**
     * Inscrit la révocation du client s'il n'en a pas déjà une, en une seule instruction : une seconde révocation ne
     * s'inscrit pas, la première fait foi.
     *
     * @return 1 si la révocation est inscrite, 0 si le client l'était déjà
     */
    @Modifying
    @Query("""
            insert into RevocationDeClientExterneJpa (client, etablissement, revoquePar, revoqueLe, motif)
            select c.identifiant, :#{#revoque.etablissement().code()}, :#{#revoque.revocation().get().trace().par()},
                   :#{#revoque.revocation().get().trace().le()}, :#{#revoque.revocation().get().motif()}
              from ClientExterneJpa c
             where c.identifiant = :#{#revoque.identifiant()}
               and not exists (select 1 from RevocationDeClientExterneJpa r where r.client = c.identifiant)
            """)
    int revoquer(@Param("revoque") ClientExterne revoque);
}
