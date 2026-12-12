package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.tache.EtatTache;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des tâches que reprend le relevé des horaires (critère 17.6; ADR-0229, ADR-0231), consommé par
 * {@link TachesAssocieesJpa} seul : en lecture, par échéance puis identifiant.
 */
public interface TachesAssocieesRepository extends Repository<TacheJpa, UUID> {

    @Query("select t from TacheJpa t where t.etablissement = :etablissement and t.usagerId in :usagers "
            + "and t.etat in :etats order by t.echeance, t.identifiant")
    List<TacheJpa> deCesUsagers(@Param("etablissement") String etablissement,
                                @Param("usagers") Collection<UUID> usagers,
                                @Param("etats") Collection<EtatTache> etats);
}
