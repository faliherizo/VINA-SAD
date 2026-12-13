package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des engagements de fin de contrat, consommé par {@link DepotFinsDeContratJpa} seul. */
public interface FinsDeContratRepository extends JpaRepository<FinDeContratJpa, String> {

    /**
     * Verrouille en écriture l'inscription de l'établissement au registre jusqu'à la fin de la transaction : les
     * enregistrements de la fin de contrat d'un même établissement passent l'un après l'autre ({@code select … for no
     * key update} sur PostgreSQL, {@code with (updlock, holdlock, rowlock)} sur SQL Server).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EtablissementJpa e where e.code = :etablissement")
    Optional<EtablissementJpa> verrouillerLEtablissement(@Param("etablissement") String etablissement);
}
