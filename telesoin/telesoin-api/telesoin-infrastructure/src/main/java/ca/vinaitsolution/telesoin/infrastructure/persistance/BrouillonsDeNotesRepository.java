package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.intervention.StatutDeBrouillon;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des brouillons de notes, consommé par {@link DepotNotesProgressivesJpa} seul. */
public interface BrouillonsDeNotesRepository extends JpaRepository<BrouillonDeNoteJpa, UUID> {

    /** Le contenu et la clôture d'un brouillon de cet établissement, à réécrire. */
    record Reecriture(UUID identifiant, String etablissement, Instant modifieA, UUID type, UUID service, String texte,
                      Integer dureeMinutes, Instant realiseeA, StatutDeBrouillon statut, UUID note, Instant closA) {
    }

    Optional<BrouillonDeNoteJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    List<BrouillonDeNoteJpa> findByEtablissementAndUsagerIdAndAuteurAndStatutOrderByModifieADescIdentifiantAsc(
            String etablissement, UUID usager, String auteur, StatutDeBrouillon statut, Limit limite);

    /** Le statut du brouillon de cet établissement, s'il existe. */
    @Query("select b.statut from BrouillonDeNoteJpa b where b.identifiant = :identifiant "
            + "and b.etablissement = :etablissement")
    Optional<StatutDeBrouillon> statut(@Param("identifiant") UUID identifiant,
                                       @Param("etablissement") String etablissement);

    /**
     * Réécrit le brouillon s'il est encore en cours, en une seule instruction : de deux enregistrements concurrents,
     * le second trouve le brouillon déjà clos et n'écrit rien, au lieu de heurter le déclencheur de la base.
     *
     * @return le nombre de brouillons réécrits, 0 ou 1
     */
    @Modifying
    @Query("""
            update BrouillonDeNoteJpa b
               set b.modifieA = :#{#r.modifieA()}, b.typeValeurId = :#{#r.type()},
                   b.serviceValeurId = :#{#r.service()}, b.texte = :#{#r.texte()},
                   b.dureeMinutes = :#{#r.dureeMinutes()}, b.realiseeA = :#{#r.realiseeA()},
                   b.statut = :#{#r.statut()}, b.noteId = :#{#r.note()}, b.closA = :#{#r.closA()}
             where b.identifiant = :#{#r.identifiant()} and b.etablissement = :#{#r.etablissement()}
               and b.statut = ca.vinaitsolution.telesoin.domain.intervention.StatutDeBrouillon.EN_COURS
            """)
    int reecrire(@Param("r") Reecriture reecriture);
}
