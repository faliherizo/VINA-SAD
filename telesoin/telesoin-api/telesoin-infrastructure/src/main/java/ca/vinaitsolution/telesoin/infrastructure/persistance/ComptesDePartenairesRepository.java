package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des comptes rattachés aux partenaires, consommé par {@link DepotPartenairesJpa} seul. */
public interface ComptesDePartenairesRepository extends JpaRepository<CompteDePartenaireJpa, UUID> {

    List<CompteDePartenaireJpa> findByEtablissementAndPartenaireOrderByRattacheLeDescIdentifiantAsc(
            String etablissement, UUID partenaire);

    Optional<CompteDePartenaireJpa> findFirstByEtablissementAndCompteAndRetireParIsNullOrderByRattacheLeDesc(
            String etablissement, String compte);

    /**
     * Inscrit le retrait du rattachement s'il n'est pas déjà retiré, en une seule instruction : de deux retraits
     * simultanés, un seul écrit.
     *
     * @return 1 si le retrait est inscrit, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            update CompteDePartenaireJpa c set c.retirePar = :#{#retrait.par()}, c.retireLe = :#{#retrait.le()},
                   c.motifRetrait = :#{#retrait.motif()}
             where c.identifiant = :compte and c.etablissement = :etablissement and c.retirePar is null
            """)
    int retirer(@Param("etablissement") String etablissement, @Param("compte") UUID compte,
                @Param("retrait") CompteDePartenaire.Retrait retrait);
}
