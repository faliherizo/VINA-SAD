package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des notes versées au DCI, consommé par {@link SourcesDCIJpa} seul. */
public interface NotesVerseesAuDciRepository extends JpaRepository<NoteVerseeAuDciJpa, NoteVerseeAuDciJpa.Cle> {

    /** Une note d'intervention à verser, avec l'identité de l'usager. */
    record NoteAVerser(UUID note, UUID rectifiee, String type, String resume, int dureeMinutes, String auteur,
                       Instant realiseeA, String nam, String nom, String prenom, LocalDate naissance) {
    }

    /**
     * Les notes de l'établissement pas encore versées, dans l'ordre de leur consignation; le type est le code externe
     * de la valeur de référentiel de la note, à défaut son code.
     */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.NotesVerseesAuDciRepository$NoteAVerser(
                       n.identifiant, n.noteRectifiee, coalesce(t.codeExterne, t.code), n.resume, n.dureeMinutes,
                       n.auteur, n.realiseeA, u.nam, u.nom, u.prenom, u.dateDeNaissance)
              from NoteInterventionJpa n
              join UsagerJpa u on u.identifiant = n.usagerId and u.etablissement = n.etablissement
              join ValeurReferentielJpa t on t.id = n.typeValeurId
             where n.etablissement = :etablissement
               and not exists (select 1 from NoteVerseeAuDciJpa v
                                where v.etablissement = n.etablissement and v.note = n.identifiant)
             order by n.consigneeA, n.identifiant
            """)
    List<NoteAVerser> enAttente(@Param("etablissement") String etablissement, Limit limite);
}
