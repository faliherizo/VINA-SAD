package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des vues de rapport enregistrées, consommé par {@link DepotVuesEnregistreesJpa} seul. */
public interface VuesDeRapportRepository extends JpaRepository<VueDeRapportJpa, UUID> {

    Optional<VueDeRapportJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    /**
     * Les siennes, celles de l'établissement et celles partagées à l'une de ses équipes : les siennes d'abord, puis par
     * nom sans égard à la casse; l'identifiant, sous sa forme textuelle, départage à l'identique sur les deux SGBD.
     */
    @Query("""
            select v from VueDeRapportJpa v
            where v.etablissement = :etablissement
              and (v.proprietaire = :utilisateur or v.partage = 'ETABLISSEMENT'
                   or (v.partage = 'EQUIPE' and v.equipeId in :equipes))
            order by case when v.proprietaire = :utilisateur then 0 else 1 end, lower(v.nom),
                     cast(v.identifiant as String)
            """)
    List<VueDeRapportJpa> visibles(@Param("etablissement") String etablissement,
                                   @Param("utilisateur") String utilisateur,
                                   @Param("equipes") Collection<UUID> equipes);

    boolean existsByEtablissementAndProprietaireAndNomAndIdentifiantNot(String etablissement, String proprietaire,
                                                                         String nom, UUID sauf);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from VueDeRapportJpa v where v.identifiant = :identifiant and v.etablissement = :etablissement")
    int deleteDeLEtablissement(@Param("etablissement") String etablissement, @Param("identifiant") UUID identifiant);
}
