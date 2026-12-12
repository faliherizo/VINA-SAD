package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data de la lecture « mes brouillons » (US-573, Q-E01-1; ADR-0181, note 6), consommé par
 * {@link BrouillonsATerminerJpa} seul : brouillons de notes et saisies de formulaires en cours de l'auteur, projetés.
 *
 * <p>La jointure sur le registre nomme l'usager et écarte le brouillon d'un usager retiré du registre. La portée
 * d'équipe exige un épisode ouvert de l'usager confié à une des équipes de la personne; la liste d'équipes n'est
 * jamais vide ({@link PorteeEnRequete}).
 */
public interface BrouillonsATerminerRepository extends Repository<BrouillonDeNoteJpa, UUID> {

    /** Un brouillon tel que l'accueil le liste : de quoi le nommer et le rouvrir, jamais son contenu. */
    record BrouillonLu(UUID identifiant, UUID usager, String prenom, String nom, String libelle, Instant modifieA) {
    }

    String DANS_LA_PORTEE = """
               and (:tous = true or exists (select 1 from EpisodeSuiviJpa e
                     where e.usagerId = b.usagerId and e.etablissement = b.etablissement
                       and e.etat in (ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi.ACTIF,
                                      ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi.SUSPENDU)
                       and e.equipeId in :equipes))
            """;

    /** Le libellé d'une note est celui de la version la plus haute de son gabarit; une note libre n'en a pas. */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.BrouillonsATerminerRepository$BrouillonLu(
                b.identifiant, b.usagerId, u.prenom, u.nom,
                (select g.libelle from GabaritDeNoteJpa g
                  where g.etablissement = b.etablissement and g.code = b.gabarit
                    and g.version = (select max(d.version) from GabaritDeNoteJpa d
                                      where d.etablissement = b.etablissement and d.code = b.gabarit)),
                b.modifieA)
              from BrouillonDeNoteJpa b
              join UsagerJpa u on u.identifiant = b.usagerId and u.etablissement = b.etablissement
             where b.etablissement = :etablissement and b.auteur = :auteur
               and b.statut = ca.vinaitsolution.telesoin.domain.intervention.StatutDeBrouillon.EN_COURS
            """ + DANS_LA_PORTEE + " order by b.modifieA desc, b.identifiant")
    List<BrouillonLu> notes(@Param("etablissement") String etablissement, @Param("auteur") String auteur,
                            @Param("tous") boolean tous, @Param("equipes") Collection<UUID> equipes, Limit limite);

    /**
     * Le libellé d'une saisie est le titre de sa version de formulaire : celle de l'établissement d'abord, la commune
     * ensuite, son code à défaut.
     */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.BrouillonsATerminerRepository$BrouillonLu(
                b.identifiant, b.usagerId, u.prenom, u.nom,
                coalesce((select max(v.titre) from QuestionnaireJpa v
                           where v.code = b.codeFormulaire and v.numeroVersion = b.numeroVersion
                             and v.etablissement = b.etablissement),
                         (select max(v.titre) from QuestionnaireJpa v
                           where v.code = b.codeFormulaire and v.numeroVersion = b.numeroVersion
                             and v.etablissement is null),
                         b.codeFormulaire),
                b.modifieeA)
              from SaisieEnCoursJpa b
              join UsagerJpa u on u.identifiant = b.usagerId and u.etablissement = b.etablissement
             where b.etablissement = :etablissement and b.auteur = :auteur
               and b.statut = ca.vinaitsolution.telesoin.domain.questionnaire.StatutDeSaisie.EN_COURS
            """ + DANS_LA_PORTEE + " order by b.modifieeA desc, b.identifiant")
    List<BrouillonLu> formulaires(@Param("etablissement") String etablissement, @Param("auteur") String auteur,
                                  @Param("tous") boolean tous, @Param("equipes") Collection<UUID> equipes,
                                  Limit limite);
}
