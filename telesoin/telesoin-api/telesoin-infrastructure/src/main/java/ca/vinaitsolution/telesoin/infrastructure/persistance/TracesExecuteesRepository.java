package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des positions des routes exécutées, consommé par {@link DepotTracesExecuteesJpa} seul. */
public interface TracesExecuteesRepository
        extends JpaRepository<PositionDeRouteExecuteeJpa, PositionDeRouteExecuteeJpa.Cle> {

    /** Une position relevée, au cent-millième de degré que la colonne garde. */
    record Releve(Instant le, BigDecimal latitude, BigDecimal longitude) {
    }

    List<PositionDeRouteExecuteeJpa> findByEtablissementAndIntervenantAndJourOrderByReleveeAAsc(String etablissement,
                                                                                               String intervenant,
                                                                                               LocalDate jour);

    /**
     * Ajoute la position, sauf si l'intervenant en a déjà une au même instant : un lot renvoyé ne double rien, même
     * reçu deux fois en même temps ({@code on conflict do nothing} sur PostgreSQL; refus de la clé compté zéro sur SQL
     * Server).
     *
     * @return 1 si la position est ajoutée, 0 si elle l'était déjà
     */
    @Modifying
    @Query("""
            insert into PositionDeRouteExecuteeJpa (etablissement, intervenant, releveeA, jour, latitude, longitude)
            values (:etablissement, :intervenant, :#{#releve.le()}, :jour, :#{#releve.latitude()},
                    :#{#releve.longitude()})
            on conflict do nothing
            """)
    int ajouter(@Param("etablissement") String etablissement, @Param("intervenant") String intervenant,
                @Param("jour") LocalDate jour, @Param("releve") Releve releve);

    /** Efface les positions des jours antérieurs à celui-ci, dans l'établissement : purge des jours échus (ADR-0207). */
    @Modifying
    @Query("delete from PositionDeRouteExecuteeJpa p where p.etablissement = :etablissement and p.jour < :jour")
    int deleteJoursAnterieurs(@Param("etablissement") String etablissement, @Param("jour") LocalDate premierJourConserve);
}
