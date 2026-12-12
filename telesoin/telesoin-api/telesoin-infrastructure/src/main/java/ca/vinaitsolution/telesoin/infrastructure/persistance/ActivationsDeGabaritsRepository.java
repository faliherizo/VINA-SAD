package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des activations de gabarits de plan, en ajout seul, consommé par {@link DepotGabaritsDePlanJpa}. */
public interface ActivationsDeGabaritsRepository extends JpaRepository<ActivationDeGabaritJpa, Long> {

    /** La plus récente activation de chaque type de plan, au plus grand numéro. */
    String DERNIERES = """
            select a from ActivationDeGabaritJpa a
             where a.etablissement = :etablissement
               and a.numero = (select max(d.numero) from ActivationDeGabaritJpa d
                                where d.etablissement = a.etablissement and d.typeValeurId = a.typeValeurId)
            """;

    /** Les dernières activations de l'établissement, dans l'ordre où elles ont été faites. */
    @Query(DERNIERES + " order by a.numero")
    List<ActivationDeGabaritJpa> dernieres(@Param("etablissement") String etablissement);

    /** La dernière activation de ce type de plan. */
    @Query(DERNIERES + " and a.typeValeurId = :type")
    Optional<ActivationDeGabaritJpa> derniere(@Param("etablissement") String etablissement, @Param("type") UUID type);
}
