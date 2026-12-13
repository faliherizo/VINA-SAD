package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des versions publiées des cycles de vie, consommé par {@link DepotCyclesDeVieJpa} seul. */
public interface VersionsDeCyclesDeVieRepository extends JpaRepository<VersionDeCycleDeVieJpa, UUID> {

    List<VersionDeCycleDeVieJpa> findByEtablissementAndObjetOrderByVersionDesc(String etablissement, String objet);

    Optional<VersionDeCycleDeVieJpa> findByEtablissementAndObjetAndVersion(String etablissement, String objet,
                                                                           int version);

    boolean existsByEtablissementAndObjetAndVersion(String etablissement, String objet, int version);

    /**
     * Verrouille en écriture l'inscription de l'établissement au registre jusqu'à la fin de la transaction : les
     * publications de cycles de vie d'un même établissement passent l'une après l'autre ({@code select … for no key
     * update} sur PostgreSQL, {@code with (updlock, holdlock, rowlock)} sur SQL Server).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EtablissementJpa e where e.code = :etablissement")
    Optional<EtablissementJpa> verrouillerLEtablissement(@Param("etablissement") String etablissement);
}
