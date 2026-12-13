package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des services couverts par les ententes, consommé par {@link EntentesDesPartenaires} seul. */
public interface ServicesDEntentesRepository extends JpaRepository<ServiceDEntenteJpa, UUID> {

    /** Les services de toutes les ententes du partenaire. */
    @Query("""
            select s from ServiceDEntenteJpa s join EntenteDePartenariatJpa e on e.identifiant = s.entente
             where s.etablissement = :etablissement and e.partenaire = :partenaire
            """)
    List<ServiceDEntenteJpa> duPartenaire(@Param("etablissement") String etablissement,
                                          @Param("partenaire") UUID partenaire);
}
