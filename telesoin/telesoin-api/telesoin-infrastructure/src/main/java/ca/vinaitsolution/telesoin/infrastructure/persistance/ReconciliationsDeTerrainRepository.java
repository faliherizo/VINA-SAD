package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des décisions de réconciliation, consommé par {@link DepotConflitsDeTerrainJpa} seul. */
public interface ReconciliationsDeTerrainRepository extends JpaRepository<ReconciliationDeTerrainJpa, UUID> {

    /** Une saisie en conflit et la décision qui l'a réglée, s'il y en a une. */
    record ConflitLu(OperationDeTerrainJpa saisie, ReconciliationDeTerrainJpa decision) {
    }

    /** Les saisies en conflit d'un usager dont cette tâche de réconciliation est née, la première reçue d'abord. */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.ReconciliationsDeTerrainRepository$ConflitLu(
                   o, r)
              from OperationDeTerrainJpa o left join ReconciliationDeTerrainJpa r on r.operation = o.identifiant
             where o.etablissement = :etablissement and o.tache = :tache
               and o.issue = ca.vinaitsolution.telesoin.domain.tournee.IssueDeLOperation.EN_CONFLIT
               and o.usager is not null
             order by o.recueA, o.identifiant
            """)
    List<ConflitLu> deLaTache(@Param("etablissement") String etablissement, @Param("tache") UUID tache, Limit limite);
}
