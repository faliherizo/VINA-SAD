package ca.vinaitsolution.telesoin.infrastructure.persistance;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Comptages sur {@code compte_utilisateur} qui disent si une session tient encore, consommés par
 * {@link ComptesEnVigueurJpa} seul. Sans transaction propre (requêtes déclarées) : appelés pendant une destruction, ils
 * empruntent la transaction en cours et voient ses suppressions non encore validées.
 */
public interface ComptesEnVigueurRepository extends Repository<CompteJpa, String> {

    /** Comptes actifs portant cette identité, dans cet établissement, s'il est dans cet état. */
    @Query("""
            select count(c) from CompteJpa c join EtablissementJpa e on e.code = c.etablissement
             where c.etablissement = :etablissement and c.identifiantMetier = :identite and c.actif = true
               and e.etat = :etat
            """)
    long compterEnVigueur(@Param("etablissement") String etablissement, @Param("identite") String identite,
                          @Param("etat") String etat);

    long countByEtablissementAndIdentifiantMetier(String etablissement, String identifiantMetier);

    long countByEtablissement(String etablissement);
}
