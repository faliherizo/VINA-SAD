package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des accès locaux autorisés, consommé par {@link DepotAccesLocauxJpa} seul. */
public interface AccesLocauxAutorisesRepository
        extends JpaRepository<AccesLocalAutoriseJpa, AccesLocalAutoriseJpa.Cle> {

    Optional<AccesLocalAutoriseJpa> findByEtablissementAndCompteAndRetireLeIsNull(String etablissement, String compte);

    List<AccesLocalAutoriseJpa> findByEtablissementAndRetireLeIsNullOrderByCompteAsc(String etablissement);

    /** Date et signe le retrait de l'accès en vigueur du compte; un accès déjà retiré garde son premier retrait. */
    @Modifying
    @Query("""
            update AccesLocalAutoriseJpa a set a.retirePar = :par, a.retireLe = :le
             where a.etablissement = :etablissement and a.compte = :compte and a.retireLe is null
            """)
    int retirer(@Param("etablissement") String etablissement, @Param("compte") String compte,
                @Param("par") String par, @Param("le") Instant le);
}
