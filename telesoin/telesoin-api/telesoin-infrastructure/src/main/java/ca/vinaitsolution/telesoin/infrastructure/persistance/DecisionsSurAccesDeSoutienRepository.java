package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des décisions sur les accès de soutien, consommé par {@link DepotAccesDeSoutienJpa} seul. */
public interface DecisionsSurAccesDeSoutienRepository
        extends JpaRepository<DecisionSurAccesDeSoutienJpa, DecisionSurAccesDeSoutienJpa.Cle> {

    List<DecisionSurAccesDeSoutienJpa> findByAccesOrderByRangAsc(UUID acces);

    /**
     * Verrouille en écriture l'inscription de l'établissement au registre jusqu'à la fin de la transaction : deux
     * décisions sur les accès d'un même établissement passent l'une après l'autre ({@code select … for no key update}
     * sur PostgreSQL, {@code with (updlock, holdlock, rowlock)} sur SQL Server). L'accès lui-même, en ajout seul, n'est
     * pas verrouillé.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EtablissementJpa e where e.code = :etablissement")
    Optional<EtablissementJpa> verrouillerLEtablissement(@Param("etablissement") String etablissement);
}
