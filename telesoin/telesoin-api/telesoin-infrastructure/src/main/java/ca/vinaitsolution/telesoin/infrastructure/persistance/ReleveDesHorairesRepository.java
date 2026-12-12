package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des occurrences relevées (critère 17.6; ADR-0229, ADR-0231), consommé par
 * {@link HorairesPlanifiesJpa} seul. Le tri total — début, puis identifiant — vient de la page demandée.
 */
public interface ReleveDesHorairesRepository extends JpaRepository<OccurrenceAuReleveJpa, UUID> {

    Page<OccurrenceAuReleveJpa> findByEtablissementAndJourBetween(String etablissement, LocalDate du, LocalDate au,
                                                                  Pageable page);

    /** Les séries de ces occurrences, dans l'établissement. */
    @Query("select i from InterventionAuReleveJpa i where i.etablissement = :etablissement "
            + "and i.identifiant in :identifiants")
    List<InterventionAuReleveJpa> interventions(@Param("etablissement") String etablissement,
                                                @Param("identifiants") Collection<UUID> identifiants);

    /** Les intervenants assignés à ces occurrences, remplacés compris, dans l'ordre de leur assignation. */
    @Query("select p from ParticipantAuReleveJpa p where p.etablissement = :etablissement "
            + "and p.occurrenceId in :occurrences order by p.assigneA, p.intervenant")
    List<ParticipantAuReleveJpa> participants(@Param("etablissement") String etablissement,
                                              @Param("occurrences") Collection<UUID> occurrences);

    /** Les intervenants remplacés sur ces occurrences. */
    @Query("select r from RetraitAuReleveJpa r where r.etablissement = :etablissement "
            + "and r.occurrenceId in :occurrences")
    List<RetraitAuReleveJpa> retraits(@Param("etablissement") String etablissement,
                                      @Param("occurrences") Collection<UUID> occurrences);

    /** Le nom affiché de chaque intervenant, par son identifiant métier. */
    @Query("select new ca.vinaitsolution.telesoin.infrastructure.persistance.ReleveDesHorairesRepository$NomDIntervenant("
            + "c.identifiantMetier, c.nomAffichage) from CompteJpa c where c.etablissement = :etablissement "
            + "and c.identifiantMetier in :intervenants")
    List<NomDIntervenant> noms(@Param("etablissement") String etablissement,
                               @Param("intervenants") Collection<String> intervenants);

    /** Le libellé de chaque équipe de l'établissement. */
    @Query("select new ca.vinaitsolution.telesoin.infrastructure.persistance.ReleveDesHorairesRepository$LibelleDEquipe("
            + "e.identifiant, e.libelle) from EquipeJpa e where e.etablissement = :etablissement")
    List<LibelleDEquipe> equipes(@Param("etablissement") String etablissement);

    /** Un intervenant et son nom affiché. */
    record NomDIntervenant(String intervenant, String nom) {
    }

    /** Une équipe et son libellé. */
    record LibelleDEquipe(UUID identifiant, String libelle) {
    }
}
