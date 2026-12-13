package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des appels de fil, consommé par {@link DepotAppelsDeFilJpa} seul. */
public interface AppelsDeFilRepository extends JpaRepository<AppelDeFilJpa, UUID> {

    /**
     * Range l'appel en entier : inscrit s'il est neuf, sinon son état et ses instants remplacent les précédents. Un appel
     * connu est mis à jour sans tentative d'insertion (aucune ligne {@code ERROR} au journal de SQL Server); entre deux
     * gestes simultanés sur un appel neuf, {@link #inserer} n'en inscrit qu'un, et l'autre remplace.
     */
    default void ranger(AppelDeFil appel) {
        if (existsById(appel.lancement().identifiant()) || inserer(appel) == 0) {
            remplacer(appel);
        }
    }

    /**
     * Insère l'appel, sauf si un geste simultané vient de l'inscrire ({@code on conflict do nothing} sur PostgreSQL;
     * refus de la clé compté zéro sur SQL Server).
     *
     * @return 1 si l'appel est inséré, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            insert into AppelDeFilJpa (identifiant, etablissement, fil, lancePar, lanceLe, avecVideo, etat, debuteLe,
                                       termineLe)
            values (:#{#appel.lancement().identifiant()}, :#{#appel.lancement().etablissement().code()},
                    :#{#appel.lancement().fil()}, :#{#appel.lancement().lancePar()}, :#{#appel.lancement().lanceLe()},
                    :#{#appel.lancement().avecVideo()}, :#{#appel.etat().name()}, :#{#appel.debuteLe().orElse(null)},
                    :#{#appel.termineLe().orElse(null)})
            on conflict do nothing
            """)
    int inserer(@Param("appel") AppelDeFil appel);

    @Modifying
    @Query("""
            update AppelDeFilJpa a set a.etat = :#{#appel.etat().name()}, a.debuteLe = :#{#appel.debuteLe().orElse(null)},
                   a.termineLe = :#{#appel.termineLe().orElse(null)}
             where a.identifiant = :#{#appel.lancement().identifiant()}
            """)
    int remplacer(@Param("appel") AppelDeFil appel);

    List<AppelDeFilJpa> findByEtablissementAndIdentifiant(String etablissement, UUID identifiant);

    @Query("""
            select a from AppelDeFilJpa a
             where a.etablissement = :etablissement and a.fil in :fils and a.etat in ('SONNE', 'EN_COURS')
             order by a.lanceLe
            """)
    List<AppelDeFilJpa> vivants(@Param("etablissement") String etablissement, @Param("fils") Collection<UUID> fils);
}
