package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.planification.AnomalieRelevee;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des anomalies relevées par la veille, consommé par {@link DepotAnomaliesReleveesJpa} seul. Retenir
 * une anomalie s'écrit en instructions JPQL, l'inscription (lecture par la clé, puis insertion si elle est nouvelle)
 * puis, si elle n'insère rien, le remplacement : deux passages simultanés laissent une seule ligne, sans exception,
 * sur les deux SGBD.
 */
public interface AnomaliesReleveesRepository extends JpaRepository<AnomalieReleveeJpa, AnomalieReleveeJpa.Cle> {

    List<AnomalieReleveeJpa> findByEtablissementAndEquipe(String etablissement, UUID equipe);

    /**
     * Inscrit l'anomalie si l'équipe ne l'a pas encore. Une anomalie connue est lue par sa clé, pas réinsérée, pour que
     * SQL Server ne refuse aucune clé (chaque refus y écrit une ligne {@code ERROR} au journal); seuls deux passages
     * simultanés passent la lecture ensemble, et {@link #inserer} les départage.
     *
     * @return 1 si elle est inscrite, 0 si l'équipe l'avait déjà
     */
    default int inscrire(String etablissement, UUID equipe, AnomalieRelevee anomalie) {
        return existsById(new AnomalieReleveeJpa.Cle(etablissement, equipe, anomalie.empreinte())) ? 0
                : inserer(etablissement, equipe, anomalie);
    }

    /**
     * Insère l'anomalie, sauf si un passage simultané vient de l'inscrire ({@code on conflict do nothing} sur
     * PostgreSQL; refus de la clé compté zéro sur SQL Server, avec sa ligne {@code ERROR} au journal).
     *
     * @return 1 si elle est insérée, 0 si l'équipe l'avait déjà
     */
    @Modifying
    @Query("""
            insert into AnomalieReleveeJpa (etablissement, equipe, empreinte, rang, resolueLe, enCours, interventionLe)
            values (:etablissement, :equipe, :#{#anomalie.empreinte()}, :#{#anomalie.rang()},
                    :#{#anomalie.resolueLe().orElse(null)}, :#{#anomalie.enCours()}, :#{#anomalie.interventionLe()})
            on conflict do nothing
            """)
    int inserer(@Param("etablissement") String etablissement, @Param("equipe") UUID equipe,
                @Param("anomalie") AnomalieRelevee anomalie);

    /** Remplace l'état de l'anomalie que l'équipe a déjà. */
    @Modifying
    @Query("""
            update AnomalieReleveeJpa a set a.rang = :#{#anomalie.rang()},
                   a.resolueLe = :#{#anomalie.resolueLe().orElse(null)}, a.enCours = :#{#anomalie.enCours()},
                   a.interventionLe = :#{#anomalie.interventionLe()}
             where a.etablissement = :etablissement and a.equipe = :equipe and a.empreinte = :#{#anomalie.empreinte()}
            """)
    int remplacer(@Param("etablissement") String etablissement, @Param("equipe") UUID equipe,
                  @Param("anomalie") AnomalieRelevee anomalie);

    /** Efface les anomalies dont l'intervention a commencé à cet instant ou avant (ADR-0117). */
    @Modifying
    @Query("""
            delete from AnomalieReleveeJpa a
             where a.etablissement = :etablissement and a.equipe = :equipe and a.interventionLe <= :instant
            """)
    int deleteCommenceesJusquA(@Param("etablissement") String etablissement, @Param("equipe") UUID equipe,
                               @Param("instant") Instant instant);
}
