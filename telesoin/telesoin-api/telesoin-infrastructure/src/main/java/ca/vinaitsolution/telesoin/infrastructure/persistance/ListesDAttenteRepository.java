package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des inscriptions en liste d'attente, consommé par {@link DepotListesDAttenteJpa} seul. */
public interface ListesDAttenteRepository extends JpaRepository<InscriptionEnListeDAttenteJpa, UUID> {

    Optional<InscriptionEnListeDAttenteJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    Optional<InscriptionEnListeDAttenteJpa> findFirstByEtablissementAndDemandeIdAndSortieAIsNull(String etablissement,
                                                                                               UUID demande);

    /**
     * Les inscriptions actives d'un service, dans la portée : rangées par le rang de leur priorité — lu de l'attribut
     * de la valeur, 99 sans rang —, puis de la plus ancienne à la plus récente. Le tri est total (identifiant en
     * dernier) : une page ne répète ni ne saute aucune ligne, sur PostgreSQL comme sur SQL Server.
     */
    @Query(value = """
            select i from InscriptionEnListeDAttenteJpa i
              left join ValeurReferentielJpa priorite on priorite.id = i.prioriteValeurId
              left join priorite.attributs rang on key(rang) = :cleDuRang
             where i.etablissement = :etablissement and i.serviceValeurId = :service and i.sortieA is null
               and (:toutes = true or i.equipeId in :equipes)
             order by coalesce(cast(value(rang) as Integer), 99), i.inscriteA, i.identifiant
            """, countQuery = """
            select count(i) from InscriptionEnListeDAttenteJpa i
             where i.etablissement = :etablissement and i.serviceValeurId = :service and i.sortieA is null
               and (:toutes = true or i.equipeId in :equipes)
            """)
    Page<InscriptionEnListeDAttenteJpa> actives(@Param("etablissement") String etablissement,
                                                @Param("service") UUID service, @Param("toutes") boolean toutes,
                                                @Param("equipes") Collection<UUID> equipes,
                                                @Param("cleDuRang") String cleDuRang, Pageable page);

    /** Dépôt Spring Data de l'historique des priorités, en ajout seul. */
    interface ChangementsDePrioriteRepository extends JpaRepository<ChangementDePrioriteJpa, UUID> {

        List<ChangementDePrioriteJpa> findByEtablissementAndInscriptionIdOrderByRangAsc(String etablissement,
                                                                                       UUID inscription);

        @Query("select c.identifiant from ChangementDePrioriteJpa c where c.inscriptionId = :inscription")
        List<UUID> identifiantsDe(@Param("inscription") UUID inscription);

        @Query("select coalesce(max(c.rang), 0) from ChangementDePrioriteJpa c where c.inscriptionId = :inscription")
        int dernierRangDe(@Param("inscription") UUID inscription);
    }
}
