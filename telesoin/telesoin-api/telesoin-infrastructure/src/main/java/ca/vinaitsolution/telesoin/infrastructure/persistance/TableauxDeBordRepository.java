package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des tableaux de bord, consommé par {@link DepotTableauxDeBordJpa} seul. */
public interface TableauxDeBordRepository extends JpaRepository<TableauDeBordJpa, UUID> {

    Optional<TableauDeBordJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    /**
     * Ceux de l'utilisateur d'abord, puis ceux partagés à l'établissement, par nom sans égard à la casse; l'identifiant,
     * sous sa forme textuelle, départage à l'identique sur les deux SGBD.
     */
    @Query("""
            select l from TableauDeBordJpa l
            where l.etablissement = :etablissement and (l.proprietaire = :utilisateur or l.partage = 'ETABLISSEMENT')
            order by case when l.proprietaire = :utilisateur then 0 else 1 end, lower(l.nom),
                     cast(l.identifiant as String)
            """)
    List<TableauDeBordJpa> visibles(@Param("etablissement") String etablissement,
                                     @Param("utilisateur") String utilisateur);

    boolean existsByEtablissementAndProprietaireAndNomAndIdentifiantNot(String etablissement, String proprietaire,
                                                                         String nom, UUID sauf);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from TableauDeBordJpa l where l.identifiant = :identifiant and l.etablissement = :etablissement")
    int deleteDeLEtablissement(@Param("etablissement") String etablissement, @Param("identifiant") UUID identifiant);
}
