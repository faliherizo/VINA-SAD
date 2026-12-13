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
     * deux géocodages simultanés. PostgreSQL l'écrit {@code on conflict do nothing}; sur SQL Server, Hibernate tente
     * l'insertion et compte zéro ligne au refus de la clé.
     *
     * @return 1 si la localisation est retenue, 0 si l'adresse l'était déjà
     */
    @Modifying
    @Query("""
            insert into LieuLocaliseJpa (etablissement, adresse, latitude, longitude, localiseLe)
            values (:etablissement, :adresse, :#{#coordonnees.latitude()}, :#{#coordonnees.longitude()}, :le)
            on conflict do nothing
            """)
    int retenir(@Param("etablissement") String etablissement, @Param("adresse") String adresse,
                @Param("coordonnees") Coordonnees coordonnees, @Param("le") Instant le);
}
