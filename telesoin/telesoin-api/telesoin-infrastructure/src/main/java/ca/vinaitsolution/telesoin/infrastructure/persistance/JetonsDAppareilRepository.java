package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des appareils mobiles enregistrés, consommé par {@link DepotJetonsDAppareilJpa} seul. */
public interface JetonsDAppareilRepository extends JpaRepository<JetonDAppareilJpa, JetonDAppareilJpa.Cle> {

    List<JetonDAppareilJpa> findByEtablissementAndUtilisateurOrderByEnregistreLeAscJetonAsc(String etablissement,
                                                                                           String utilisateur);

    /**
     * Enregistre l'appareil : inscrit s'il est inconnu, sinon son utilisateur, sa plateforme et l'instant sont remplacés.
     * Un jeton connu est mis à jour sans tentative d'insertion (aucune ligne {@code ERROR} au journal de SQL Server);
     * entre deux enregistrements simultanés du même jeton, {@link #inserer} n'en inscrit qu'un, et l'autre remplace.
     */
    default void enregistrer(JetonDAppareil jeton) {
        if (existsById(new JetonDAppareilJpa.Cle(jeton.etablissement().code(), jeton.jeton())) || inserer(jeton) == 0) {
            remplacer(jeton);
        }
    }

    /**
     * Insère l'appareil, sauf si un enregistrement simultané vient de le faire ({@code on conflict do nothing} sur
     * PostgreSQL; refus de la clé compté zéro sur SQL Server).
     *
     * @return 1 si l'appareil est inséré, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            insert into JetonDAppareilJpa (etablissement, jeton, utilisateur, plateforme, enregistreLe)
            values (:#{#jeton.etablissement().code()}, :#{#jeton.jeton()}, :#{#jeton.utilisateur()},
                    :#{#jeton.plateforme().name()}, :#{#jeton.enregistreLe()})
            on conflict do nothing
            """)
    int inserer(@Param("jeton") JetonDAppareil jeton);

    @Modifying
    @Query("""
            update JetonDAppareilJpa j set j.utilisateur = :#{#jeton.utilisateur()},
                   j.plateforme = :#{#jeton.plateforme().name()}, j.enregistreLe = :#{#jeton.enregistreLe()}
             where j.etablissement = :#{#jeton.etablissement().code()} and j.jeton = :#{#jeton.jeton()}
            """)
    int remplacer(@Param("jeton") JetonDAppareil jeton);
}
