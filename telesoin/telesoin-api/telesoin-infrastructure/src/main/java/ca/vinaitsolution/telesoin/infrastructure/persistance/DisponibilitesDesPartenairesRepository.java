package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des disponibilités des partenaires, consommé par {@link DepotDisponibilitesDesPartenairesJpa}
 * seul.
 */
public interface DisponibilitesDesPartenairesRepository extends JpaRepository<DisponibiliteDuPartenaireJpa, UUID> {

    /** Les disponibilités du partenaire qui courent encore ce jour-là, les plus récemment déclarées d'abord. */
    @Query("""
            select d from DisponibiliteDuPartenaireJpa d
             where d.etablissement = :etablissement and d.partenaire = :partenaire and d.au >= :jour
             order by d.declareeLe desc, d.identifiant
            """)
    List<DisponibiliteDuPartenaireJpa> depuis(@Param("etablissement") String etablissement,
                                              @Param("partenaire") UUID partenaire, @Param("jour") LocalDate jour);
}
