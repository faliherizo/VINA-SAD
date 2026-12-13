package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** Dépôt Spring Data des jours fériés du contrat, consommé par {@link JoursFeriesJpa} seul. */
public interface JoursFeriesRepository extends JpaRepository<JourFerieJpa, LocalDate> {

    List<JourFerieJpa> findAllByOrderByJourAsc();

    /** Les seuls jours, pour les calendriers. */
    @Query("select j.jour from JourFerieJpa j")
    List<LocalDate> jours();
}
