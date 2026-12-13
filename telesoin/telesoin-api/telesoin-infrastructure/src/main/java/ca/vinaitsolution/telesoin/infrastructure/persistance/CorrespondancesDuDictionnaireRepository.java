package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des correspondances du dictionnaire, consommé par {@link DepotDictionnaireJpa} seul. */
public interface CorrespondancesDuDictionnaireRepository
        extends JpaRepository<CorrespondanceDuDictionnaireJpa, UUID> {

    /** Celles de l'établissement, par début de validité puis par code. */
    @Query("""
            select c from CorrespondanceDuDictionnaireJpa c where c.etablissement = :etablissement
            order by c.valideDu, c.code, cast(c.identifiant as String)
            """)
    List<CorrespondanceDuDictionnaireJpa> deLEtablissement(@Param("etablissement") String etablissement);

    /** Celles d'une fiche, dans le même ordre. */
    @Query("""
            select c from CorrespondanceDuDictionnaireJpa c where c.etablissement = :etablissement
               and c.entreeId = :entree
            order by c.valideDu, c.code, cast(c.identifiant as String)
            """)
    List<CorrespondanceDuDictionnaireJpa> deLEntree(@Param("etablissement") String etablissement,
                                                    @Param("entree") UUID entree);

    Optional<CorrespondanceDuDictionnaireJpa> findByIdentifiantAndEtablissement(UUID identifiant,
                                                                               String etablissement);
}
