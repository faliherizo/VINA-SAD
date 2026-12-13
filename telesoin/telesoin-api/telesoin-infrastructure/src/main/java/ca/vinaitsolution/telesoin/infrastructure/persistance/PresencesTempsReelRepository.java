package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * Présence partagée entre les instances de l'API (Devis 17.5; ADR-0191, ADR-0224), consommée par
 * {@code RegistreDePresenceEnBase} seul. Chaque instruction est sa propre transaction, comme les instructions JDBC
 * qu'elle remplace : la présence n'exige aucune atomicité entre elles.
 *
 * <p>Ouvrir une connexion s'écrit en trois instructions, sûres sous concurrence sur les deux SGBD : la reprise de la
 * connexion si elle existe ({@link #rouvrir}), sinon son insertion ({@link #ouvrir}), puis, si une ouverture simultanée
 * l'a insérée entre-temps, de nouveau sa reprise. Une connexion connue n'est donc jamais réinsérée : aucune clé n'est
 * heurtée hors d'une vraie course.
 */
public interface PresencesTempsReelRepository extends Repository<PresenceTempsReelJpa, PresenceTempsReelJpa.Cle> {

    /** @return 1 si la connexion existait et repart de cet instant, sous ce titulaire; 0 sinon */
    @Transactional
    @Modifying
    @Query("""
            update PresenceTempsReelJpa p set p.utilisateur = :utilisateur, p.renouveleeA = :a
             where p.instance = :instance and p.sessionStomp = :session
            """)
    int rouvrir(@Param("instance") String instance, @Param("session") String session,
                @Param("utilisateur") String utilisateur, @Param("a") Instant a);

    /**
     * Insère la connexion, sauf si une ouverture simultanée vient de l'insérer ({@code on conflict do nothing} sur
     * PostgreSQL; refus de la clé compté zéro sur SQL Server, avec sa ligne {@code ERROR} au journal).
     *
     * @return 1 si elle est insérée, 0 sinon
     */
    @Transactional
    @Modifying
    @Query("""
            insert into PresenceTempsReelJpa (instance, sessionStomp, utilisateur, renouveleeA)
            values (:instance, :session, :utilisateur, :a)
            on conflict do nothing
            """)
    int ouvrir(@Param("instance") String instance, @Param("session") String session,
               @Param("utilisateur") String utilisateur, @Param("a") Instant a);

    @Transactional
    @Modifying
    @Query("delete from PresenceTempsReelJpa p where p.instance = :instance and p.sessionStomp = :session")
    int deleteLaConnexion(@Param("instance") String instance, @Param("session") String session);

    @Transactional(readOnly = true)
    @Query("""
            select case when count(p) > 0 then true else false end from PresenceTempsReelJpa p
             where p.utilisateur = :utilisateur and p.renouveleeA > :seuil
            """)
    boolean estEnLigne(@Param("utilisateur") String utilisateur, @Param("seuil") Instant seuil);

    @Transactional(readOnly = true)
    @Query("select distinct p.utilisateur from PresenceTempsReelJpa p where p.renouveleeA > :seuil")
    List<String> enLigne(@Param("seuil") Instant seuil);

    @Transactional
    @Modifying
    @Query("update PresenceTempsReelJpa p set p.renouveleeA = :a where p.instance = :instance")
    int renouveler(@Param("instance") String instance, @Param("a") Instant a);

    /** Oublie les connexions qu'aucune instance ne renouvelle plus. */
    @Transactional
    @Modifying
    @Query("delete from PresenceTempsReelJpa p where p.renouveleeA <= :seuil")
    int deletePerimees(@Param("seuil") Instant seuil);

    /** Oublie les connexions d'une instance à son arrêt ordonné. */
    @Transactional
    @Modifying
    @Query("delete from PresenceTempsReelJpa p where p.instance = :instance")
    int deleteDeLInstance(@Param("instance") String instance);
}
