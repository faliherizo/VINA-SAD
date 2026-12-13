package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des identifiants sources des fiches d'usagers, consommé par {@link DepotFichesUsagerJpa}. */
public interface IdentifiantsSourcesDesFichesRepository
        extends JpaRepository<IdentifiantSourceDeLaFicheJpa, RangDansLaFiche> {

    List<IdentifiantSourceDeLaFicheJpa> findByEtablissementAndUsagerId(String etablissement, UUID usager);

    List<IdentifiantSourceDeLaFicheJpa> findByEtablissementAndUsagerIdInOrderByRangAsc(String etablissement,
                                                                                       Collection<UUID> usagers);

    @Query("""
            select i.usagerId from IdentifiantSourceDeLaFicheJpa i
            where i.etablissement = :etablissement and i.systeme = :systeme and i.valeur = :valeur
            """)
    List<UUID> porteurs(@Param("etablissement") String etablissement, @Param("systeme") UUID systeme,
                        @Param("valeur") String valeur);
}
