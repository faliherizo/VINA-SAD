package ca.vinaitsolution.telesoin.infrastructure.persistance;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des versions enveloppées du sel, consommé par {@link DepotSelsEnveloppesJpa} seul. */
public interface SelsEnveloppesRepository extends JpaRepository<SelEnveloppeJpa, SelEnveloppeJpa.Cle> {

    List<SelEnveloppeJpa> findByEtablissementOrderByVersionAsc(String etablissement);

    /**
     * Verrouille en écriture l'inscription de l'établissement au registre jusqu'à la fin de la transaction : les
     * créations de sel d'un même établissement passent l'une après l'autre ({@code select … for update} sur
     * PostgreSQL, {@code with (updlock, holdlock, rowlock)} sur SQL Server).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EtablissementJpa e where e.code = :etablissement")
    Optional<EtablissementJpa> verrouillerLEtablissement(@Param("etablissement") String etablissement);
}
