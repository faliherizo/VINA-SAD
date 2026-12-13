package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotEchanges;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des accusés des messages d'échange, consommé par {@link DepotEchangesJpa} seul. */
public interface AccusesDeMessagesRepository
        extends JpaRepository<AccuseDeMessageDEchangeJpa, AccuseDeMessageDEchangeJpa.Cle> {

    List<AccuseDeMessageDEchangeJpa> findByEtablissementAndFilIn(String etablissement, Collection<UUID> fils);

    /**
     * Inscrit l'accusé, sauf si le compte a déjà accusé le message de cette sorte : le premier fait foi. Un accusé connu
     * est lu, pas réinséré; {@link #inserer} départage deux accusés simultanés.
     */
    default int accuser(DepotEchanges.Accuse accuse) {
        return existsById(new AccuseDeMessageDEchangeJpa.Cle(accuse.message(), accuse.compte(), accuse.lu())) ? 0
                : inserer(accuse);
    }

    /**
     * Insère l'accusé, sauf si un accusé simultané vient de l'inscrire ({@code on conflict do nothing} sur PostgreSQL;
     * refus de la clé compté zéro sur SQL Server).
     *
     * @return 1 si l'accusé est inséré, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            insert into AccuseDeMessageDEchangeJpa (message, compte, lu, etablissement, fil, accuseLe)
            values (:#{#accuse.message()}, :#{#accuse.compte()}, :#{#accuse.lu()}, :#{#accuse.etablissement().code()},
                    :#{#accuse.fil()}, :#{#accuse.le()})
            on conflict do nothing
            """)
    int inserer(@Param("accuse") DepotEchanges.Accuse accuse);
}
