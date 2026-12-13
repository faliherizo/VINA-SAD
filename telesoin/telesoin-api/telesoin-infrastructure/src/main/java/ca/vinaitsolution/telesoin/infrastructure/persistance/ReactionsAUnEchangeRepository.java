package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des gestes de réaction aux messages d'échange, consommé par {@link DepotEchangesJpa} seul. */
public interface ReactionsAUnEchangeRepository extends JpaRepository<ReactionAUnEchangeJpa, UUID> {

    /**
     * Les réactions en vigueur dans ces fils : pour chaque compte, message et réaction, le dernier geste, s'il la pose —
     * celui qu'aucun geste plus récent ne suit (à instants égaux, celui de plus grand identifiant), en sous-requête
     * corrélée commune aux SGBD plutôt qu'en fonction de fenêtre.
     */
    @Query("""
            select r from ReactionAUnEchangeJpa r
             where r.etablissement = :etablissement and r.fil in :fils and r.posee = true
               and not exists (select 1 from ReactionAUnEchangeJpa suivant
                                where suivant.etablissement = r.etablissement and suivant.message = r.message
                                  and suivant.compte = r.compte and suivant.reaction = r.reaction
                                  and (suivant.gesteLe > r.gesteLe
                                       or suivant.gesteLe = r.gesteLe and suivant.identifiant > r.identifiant))
             order by r.gesteLe
            """)
    List<ReactionAUnEchangeJpa> enVigueur(@Param("etablissement") String etablissement,
                                          @Param("fils") Collection<UUID> fils);
}
