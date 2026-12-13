package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des plages des exceptions d'horaire, consommé par {@link DepotExceptionsDHoraireJpa} seul. */
public interface PlagesDesExceptionsDHoraireRepository extends JpaRepository<PlageDExceptionDHoraireJpa, UUID> {

    List<PlageDExceptionDHoraireJpa> findByEtablissementAndExceptionOrderByRangAsc(String etablissement,
                                                                                  UUID exception);

    /**
     * Les plages des exceptions de ces intervenants entre ces deux jours compris, par exception et par rang : une
     * seule requête, filtrée comme les exceptions elles-mêmes, quel que soit leur nombre.
     */
    @Query("""
            select p from PlageDExceptionDHoraireJpa p
             where p.etablissement = :etablissement and p.exception in (
                   select e.identifiant from ExceptionDHoraireJpa e
                    where e.etablissement = :etablissement and e.intervenant in :intervenants
                      and e.date between :du and :au)
             order by p.exception, p.rang
            """)
    List<PlageDExceptionDHoraireJpa> desExceptions(@Param("etablissement") String etablissement,
                                                   @Param("intervenants") Collection<String> intervenants,
                                                   @Param("du") LocalDate du, @Param("au") LocalDate au);
}
