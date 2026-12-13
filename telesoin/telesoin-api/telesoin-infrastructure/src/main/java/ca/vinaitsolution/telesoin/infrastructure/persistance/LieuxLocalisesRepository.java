package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des lieux déjà localisés, consommé par {@link DepotLieuxJpa} seul. */
public interface LieuxLocalisesRepository extends JpaRepository<LieuLocaliseJpa, LieuLocaliseJpa.Cle> {

    Optional<LieuLocaliseJpa> findByEtablissementAndAdresse(String etablissement, String adresse);

    /**
     * Retient la localisation d'une adresse, sauf si l'établissement la connaît déjà : la première fait foi, même entre
     * deux géocodages simultanés. Une adresse connue est lue par sa clé, pas réinsérée : sur SQL Server, chaque clé
     * refusée écrit une ligne {@code ERROR} au journal, que l'exploitation lirait comme une panne (2026-12-13). Seuls
     * deux géocodages simultanés de la même adresse passent la lecture ensemble; {@link #inserer} les départage.
     *
     * @return 1 si la localisation est retenue, 0 si l'adresse l'était déjà
     */
    default int retenir(String etablissement, String adresse, Coordonnees coordonnees, Instant le) {
        return existsById(new LieuLocaliseJpa.Cle(etablissement, adresse)) ? 0
                : inserer(etablissement, adresse, coordonnees, le);
    }

    /**
     * Insère la localisation, sauf si une autre vient de l'être : {@code on conflict do nothing} sur PostgreSQL; sur
     * SQL Server, Hibernate tente l'insertion et compte zéro ligne au refus de la clé (une ligne {@code ERROR} au
     * journal, rare : seulement si deux géocodages se croisent entre la lecture et l'insertion).
     *
     * @return 1 si la localisation est insérée, 0 si l'adresse l'était déjà
     */
    @Modifying
    @Query("""
            insert into LieuLocaliseJpa (etablissement, adresse, latitude, longitude, localiseLe)
            values (:etablissement, :adresse, :#{#coordonnees.latitude()}, :#{#coordonnees.longitude()}, :le)
            on conflict do nothing
            """)
    int inserer(@Param("etablissement") String etablissement, @Param("adresse") String adresse,
                @Param("coordonnees") Coordonnees coordonnees, @Param("le") Instant le);
}
