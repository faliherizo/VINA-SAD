package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** La file des demandes d'accès au portail (US-650, Liquibase 378 / 379). */
public interface DemandesDAccesAuPortailRepository extends JpaRepository<DemandeDAccesAuPortailJpa, UUID> {

    Optional<DemandeDAccesAuPortailJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    /** Les demandes en attente non échues, les plus anciennes d'abord; l'identifiant départage. */
    Page<DemandeDAccesAuPortailJpa> findByEtablissementAndEtatAndEcheanceAfterOrderByRecueAAscIdentifiantAsc(
            String etablissement, String etat, Instant maintenant, Pageable page);

    List<DemandeDAccesAuPortailJpa> findByEtablissementAndEtatAndExamineeAIsNullOrderByRecueAAscIdentifiantAsc(
            String etablissement, String etat);

    @Modifying
    @Query("delete from DemandeDAccesAuPortailJpa d where d.etablissement = :etablissement and d.echeance <= :maintenant")
    int deleteEchues(@Param("etablissement") String etablissement, @Param("maintenant") Instant maintenant);

    /** US-650 : les fiches de l'établissement nées tel jour, pour la concordance d'une demande. */
    interface FichesParNaissanceRepository extends org.springframework.data.repository.Repository<UsagerJpa, UUID> {

        List<UsagerJpa> findByEtablissementAndDateDeNaissance(String etablissement, LocalDate dateDeNaissance);
    }
}
