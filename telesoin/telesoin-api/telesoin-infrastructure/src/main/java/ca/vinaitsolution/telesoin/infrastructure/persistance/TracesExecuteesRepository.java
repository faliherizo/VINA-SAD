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
     * reçu deux fois en même temps. Une position connue est lue par sa clé, pas réinsérée, pour que SQL Server ne
     * refuse aucune clé (chaque refus y écrit une ligne {@code ERROR} au journal); seuls deux lots simultanés passent
     * la lecture ensemble, et {@link #inserer} les départage.
     *
     * @return 1 si la position est ajoutée, 0 si elle l'était déjà
     */
    default int ajouter(String etablissement, String intervenant, LocalDate jour, Releve releve) {
        return existsById(new PositionDeRouteExecuteeJpa.Cle(etablissement, intervenant, releve.le())) ? 0
                : inserer(etablissement, intervenant, jour, releve);
    }

    /**
     * Insère la position, sauf si un lot simultané vient de l'ajouter ({@code on conflict do nothing} sur PostgreSQL;
     * refus de la clé compté zéro sur SQL Server, avec sa ligne {@code ERROR} au journal).
     *
     * @return 1 si la position est insérée, 0 si elle l'était déjà
     */
    @Modifying
    @Query("""
            insert into PositionDeRouteExecuteeJpa (etablissement, intervenant, releveeA, jour, latitude, longitude)
            values (:etablissement, :intervenant, :#{#releve.le()}, :jour, :#{#releve.latitude()},
                    :#{#releve.longitude()})
            on conflict do nothing
            """)
    int inserer(@Param("etablissement") String etablissement, @Param("intervenant") String intervenant,
                @Param("jour") LocalDate jour, @Param("releve") Releve releve);

    /** Efface les positions des jours antérieurs à celui-ci, dans l'établissement : purge des jours échus (ADR-0207). */
    @Modifying
    @Query("delete from PositionDeRouteExecuteeJpa p where p.etablissement = :etablissement and p.jour < :jour")
    int deleteJoursAnterieurs(@Param("etablissement") String etablissement, @Param("jour") LocalDate premierJourConserve);
}
