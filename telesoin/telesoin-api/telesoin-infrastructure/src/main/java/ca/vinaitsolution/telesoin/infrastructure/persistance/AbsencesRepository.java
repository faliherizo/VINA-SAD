package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des absences des intervenants, consommé par {@link DepotAbsencesJpa} seul. */
public interface AbsencesRepository extends JpaRepository<AbsenceDIntervenantJpa, UUID> {

    boolean existsByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    Optional<AbsenceDIntervenantJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    /** Les absences de ces intervenants qui chevauchent la période [du, au[. */
    @Query("""
            select a from AbsenceDIntervenantJpa a
             where a.etablissement = :etablissement and a.intervenant in :intervenants
               and a.debut < :au and a.fin > :du
             order by a.debut, a.identifiant
            """)
    List<AbsenceDIntervenantJpa> chevauchant(@Param("etablissement") String etablissement,
                                             @Param("intervenants") Collection<String> intervenants,
                                             @Param("du") Instant du, @Param("au") Instant au);

    /**
     * Inscrit l'annulation si l'absence ne l'est pas encore, en une seule instruction : une seconde annulation ne
     * réécrit pas la première.
     */
    @Modifying
    @Query("""
            update AbsenceDIntervenantJpa a
               set a.annuleePar = :par, a.annuleeA = :le, a.motifAnnulation = :motif
             where a.identifiant = :absence and a.etablissement = :etablissement and a.annuleeA is null
            """)
    int annuler(@Param("absence") UUID absence, @Param("etablissement") String etablissement,
                @Param("par") String par, @Param("le") Instant le, @Param("motif") String motif);
}
