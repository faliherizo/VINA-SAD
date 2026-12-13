package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.EnvoiDeNotification;
import ca.vinaitsolution.telesoin.domain.notification.NotificationPoussee;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data de la boîte d'envoi, consommé par {@link BoiteDEnvoiJpa} et {@link RecusDeLivraisonJpa}. */
public interface EnvoisDeNotificationRepository extends JpaRepository<EnvoiDeNotificationJpa, UUID> {

    boolean existsByEtablissementAndCleDIdempotenceAndCanal(String etablissement, String cleDIdempotence, String canal);

    /**
     * Dépose l'envoi, sauf si l'établissement a déjà la même clé d'idempotence sur ce canal : le premier dépôt fait foi,
     * même entre deux dépôts simultanés. Une clé connue est lue, pas réinsérée, pour que SQL Server ne refuse aucune clé
     * (chaque refus y écrit une ligne {@code ERROR} au journal); seuls deux dépôts simultanés passent la lecture
     * ensemble, et {@link #inserer} les départage.
     *
     * @return 1 si l'envoi est déposé, 0 s'il l'était déjà
     */
    default int deposer(EnvoiDeNotification envoi) {
        NotificationPoussee notification = envoi.notification();
        return existsByEtablissementAndCleDIdempotenceAndCanal(notification.etablissement().code(),
                notification.cleDIdempotence(), notification.canal().name()) ? 0 : inserer(envoi);
    }

    /**
     * Insère l'envoi, sauf si un dépôt simultané vient d'inscrire sa clé ({@code on conflict do nothing} sur
     * PostgreSQL; refus de l'unicité compté zéro sur SQL Server, avec sa ligne {@code ERROR} au journal).
     *
     * @return 1 si l'envoi est inséré, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            insert into EnvoiDeNotificationJpa (identifiant, etablissement, destinataire, sujet, canal, cleDIdempotence,
                                                creeLe, etat, tentatives, prochaineTentative)
            values (:#{#envoi.notification().identifiant()}, :#{#envoi.notification().etablissement().code()},
                    :#{#envoi.notification().destinataire()}, :#{#envoi.notification().sujet().name()},
                    :#{#envoi.notification().canal().name()}, :#{#envoi.notification().cleDIdempotence()},
                    :#{#envoi.notification().creeeLe()}, :#{#envoi.etat().name()}, :#{#envoi.tentatives()},
                    :#{#envoi.prochaineTentative()})
            on conflict do nothing
            """)
    int inserer(@Param("envoi") EnvoiDeNotification envoi);

    @Query("""
            select e from EnvoiDeNotificationJpa e
             where e.etat = 'EN_ATTENTE' and e.prochaineTentative <= :maintenant
             order by e.prochaineTentative, e.creeLe, e.identifiant
            """)
    List<EnvoiDeNotificationJpa> dus(@Param("maintenant") Instant maintenant, Limit limite);

    /** Range l'état de l'envoi après sa tentative. */
    @Modifying
    @Query("""
            update EnvoiDeNotificationJpa e set e.etat = :#{#envoi.etat().name()}, e.tentatives = :#{#envoi.tentatives()},
                   e.prochaineTentative = :#{#envoi.prochaineTentative()}
             where e.identifiant = :#{#envoi.notification().identifiant()}
               and e.etablissement = :#{#envoi.notification().etablissement().code()}
            """)
    int consigner(@Param("envoi") EnvoiDeNotification envoi);

    @Query("""
            select e from EnvoiDeNotificationJpa e
             where e.etablissement = :etablissement and e.destinataire = :destinataire and e.canal = :canal
               and e.etat = 'LIVREE' and e.creeLe >= :depuis
             order by e.creeLe desc, e.identifiant
            """)
    List<EnvoiDeNotificationJpa> livrees(@Param("etablissement") String etablissement,
                                         @Param("destinataire") String destinataire, @Param("canal") String canal,
                                         @Param("depuis") Instant depuis);

    /**
     * Verrouille l'envoi en écriture jusqu'à la fin de la transaction : les lignes que son journal reçoit s'ajoutent
     * l'une après l'autre ({@code select … for update} sur PostgreSQL, {@code with (updlock, holdlock, rowlock)} sur
     * SQL Server, sur la seule clé de l'envoi).
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from EnvoiDeNotificationJpa e where e.identifiant = :envoi")
    Optional<EnvoiDeNotificationJpa> verrouiller(@Param("envoi") UUID envoi);
}
