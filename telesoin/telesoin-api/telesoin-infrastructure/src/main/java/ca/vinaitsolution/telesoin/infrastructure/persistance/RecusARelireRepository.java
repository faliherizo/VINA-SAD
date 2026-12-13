package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.RecuARelire;
import ca.vinaitsolution.telesoin.domain.notification.ReleveDuRecu;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des reçus à relire, consommé par {@link BoiteDEnvoiJpa} et {@link RecusDeLivraisonJpa}. */
public interface RecusARelireRepository extends JpaRepository<RecuARelireJpa, RecuARelireJpa.Cle> {

    /**
     * Inscrit le reçu, sauf si l'établissement connaît déjà son ticket : le premier fait foi. Un ticket connu est lu,
     * pas réinséré (aucune ligne {@code ERROR} au journal de SQL Server); {@link #inserer} départage deux inscriptions
     * simultanées.
     *
     * @return 1 si le reçu est inscrit, 0 s'il l'était déjà
     */
    default int inscrire(RecuARelire recu) {
        return existsById(new RecuARelireJpa.Cle(recu.etablissement().code(), recu.ticket())) ? 0 : inserer(recu);
    }

    /**
     * Insère le reçu, sauf si une inscription simultanée vient de le faire ({@code on conflict do nothing} sur
     * PostgreSQL; refus de la clé compté zéro sur SQL Server).
     *
     * @return 1 si le reçu est inséré, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            insert into RecuARelireJpa (etablissement, ticket, envoi, jeton, accepteLe)
            values (:#{#recu.etablissement().code()}, :#{#recu.ticket()}, :#{#recu.envoi()}, :#{#recu.jeton()},
                    :#{#recu.accepteLe()})
            on conflict do nothing
            """)
    int inserer(@Param("recu") RecuARelire recu);

    @Query("""
            select r from RecuARelireJpa r where r.reluLe is null and r.accepteLe <= :avant
             order by r.accepteLe, r.ticket
            """)
    List<RecuARelireJpa> aRelire(@Param("avant") Instant avant, Limit limite);

    /**
     * Marque le reçu relu, s'il ne l'est pas encore : une seule relecture l'emporte, même entre deux relectures
     * simultanées — la seconde attend la première, puis ne trouve plus rien à marquer.
     *
     * @return 1 si le reçu est marqué par cette relecture, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            update RecuARelireJpa r set r.reluLe = :#{#releve.le()}
             where r.etablissement = :#{#releve.recu().etablissement().code()}
               and r.ticket = :#{#releve.recu().ticket()} and r.reluLe is null
            """)
    int marquerRelu(@Param("releve") ReleveDuRecu releve);
}
