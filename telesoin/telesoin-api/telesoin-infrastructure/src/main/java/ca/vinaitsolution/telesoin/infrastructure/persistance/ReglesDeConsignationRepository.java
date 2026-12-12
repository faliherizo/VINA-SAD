package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des règles de consignation, en ajout seul, consommé par {@link DepotReglesDeConsignationJpa}. */
public interface ReglesDeConsignationRepository extends JpaRepository<RegleDeConsignationJpa, UUID> {

    /** Une règle qu'aucune définition plus récente du même type d'information ne remplace. */
    String EN_VIGUEUR = """
            select r from RegleDeConsignationJpa r
             where r.etablissement = :etablissement
               and not exists (select 1 from RegleDeConsignationJpa plusRecente
                                where plusRecente.etablissement = r.etablissement and plusRecente.nature = r.nature
                                  and plusRecente.reference = r.reference and plusRecente.definieA > r.definieA)
            """;

    /** Les règles en vigueur de l'établissement, rangées par nature puis par type d'information. */
    @Query(EN_VIGUEUR + " order by r.nature, r.reference")
    List<RegleDeConsignationJpa> enVigueur(@Param("etablissement") String etablissement);

    /** La règle en vigueur de ce type d'information. */
    @Query(EN_VIGUEUR + " and r.nature = :nature and r.reference = :reference")
    Optional<RegleDeConsignationJpa> enVigueur(@Param("etablissement") String etablissement,
                                               @Param("nature") NatureDeConsignation nature,
                                               @Param("reference") String reference);
}
