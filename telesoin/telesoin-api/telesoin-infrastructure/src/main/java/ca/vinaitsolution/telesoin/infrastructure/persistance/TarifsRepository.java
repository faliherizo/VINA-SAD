package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des tarifs d'entente, consommé par {@link DepotFacturationJpa} seul. */
public interface TarifsRepository extends JpaRepository<TarifJpa, UUID> {

    /** Les tarifs des ententes du prestataire, par date de début. */
    @Query("""
            select t from TarifJpa t join EntenteDePartenariatJpa e on e.identifiant = t.entente
             where t.etablissement = :etablissement and e.partenaire = :partenaire
             order by t.du
            """)
    List<TarifJpa> duPartenaire(@Param("etablissement") String etablissement, @Param("partenaire") UUID partenaire);
}
