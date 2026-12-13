package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des exceptions d'horaire, consommé par {@link DepotExceptionsDHoraireJpa} seul. */
public interface ExceptionsDHoraireRepository extends JpaRepository<ExceptionDHoraireJpa, UUID> {

    boolean existsByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    Optional<ExceptionDHoraireJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    List<ExceptionDHoraireJpa> findByEtablissementAndIntervenantInAndDateBetweenOrderByDateAscConsigneAAsc(
            String etablissement, Collection<String> intervenants, LocalDate du, LocalDate au);

    /**
     * Inscrit l'annulation si l'exception ne l'est pas encore, en une seule instruction : une seconde annulation ne
     * réécrit pas la première.
     */
    @Modifying
    @Query("""
            update ExceptionDHoraireJpa e
               set e.annuleePar = :par, e.annuleeA = :le, e.motifAnnulation = :motif
             where e.identifiant = :exception and e.etablissement = :etablissement and e.annuleeA is null
            """)
    int annuler(@Param("exception") UUID exception, @Param("etablissement") String etablissement,
                @Param("par") String par, @Param("le") Instant le, @Param("motif") String motif);
}
