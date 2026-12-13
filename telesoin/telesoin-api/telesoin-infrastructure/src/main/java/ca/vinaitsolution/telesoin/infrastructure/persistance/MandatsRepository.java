package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des mandats confiés aux partenaires, consommé par {@link DepotMandatsJpa} seul. */
public interface MandatsRepository extends JpaRepository<MandatJpa, UUID> {

    Optional<MandatJpa> findByEtablissementAndIdentifiant(String etablissement, UUID identifiant);

    List<MandatJpa> findByEtablissementAndPartenaireOrderByConfieLeDescIdentifiantAsc(String etablissement,
                                                                                     UUID partenaire);

    List<MandatJpa> findByEtablissementOrderByConfieLeDescIdentifiantAsc(String etablissement);

    List<MandatJpa> findByEtablissementAndEquipeInOrderByConfieLeDescIdentifiantAsc(String etablissement,
                                                                                   Collection<UUID> equipes);

    /**
     * Inscrit la fin du mandat s'il n'a pas déjà pris fin, en une seule instruction : de deux fins simultanées, une
     * seule écrit.
     *
     * @return 1 si la fin est inscrite, 0 s'il avait déjà pris fin
     */
    @Modifying
    @Query("""
            update MandatJpa m set m.terminePar = :#{#fin.par()}, m.termineLe = :#{#fin.le()},
                   m.motifFin = :#{#fin.motif()}
             where m.identifiant = :mandat and m.etablissement = :etablissement and m.terminePar is null
            """)
    int terminer(@Param("etablissement") String etablissement, @Param("mandat") UUID mandat,
                 @Param("fin") Mandat.Fin fin);
}
