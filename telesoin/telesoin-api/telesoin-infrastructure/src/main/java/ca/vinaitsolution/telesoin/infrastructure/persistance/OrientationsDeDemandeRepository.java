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

/** Dépôt Spring Data des orientations de demandes, consommé par {@link DepotOrientationsJpa} seul. */
public interface OrientationsDeDemandeRepository extends JpaRepository<OrientationDeDemandeJpa, UUID> {

    /** La réponse à inscrire sur l'orientation de cet établissement. */
    record Reponse(UUID orientation, String etablissement, String statut, String par, Instant le, String motif) {
    }

    Optional<OrientationDeDemandeJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    List<OrientationDeDemandeJpa> findByEtablissementAndDemandeIdOrderByProposeeADescIdentifiantAsc(
            String etablissement, UUID demande);

    List<OrientationDeDemandeJpa> findByEtablissementAndDestinataireTypeAndDestinatairePartenaireOrderByProposeeADescIdentifiantAsc(
            String etablissement, String type, UUID partenaire);

    /** Les orientations sans réponse adressées à une équipe de la portée, les plus anciennes d'abord. */
    @Query("""
            select o from OrientationDeDemandeJpa o
             where o.etablissement = :etablissement and o.statut = 'PROPOSEE' and o.destinataireType = 'EQUIPE'
               and (:toutes = true or o.destinataireEquipe in :equipes)
             order by o.proposeeA, o.identifiant
            """)
    List<OrientationDeDemandeJpa> enAttente(@Param("etablissement") String etablissement,
                                            @Param("toutes") boolean toutes,
                                            @Param("equipes") Collection<UUID> equipes);

    /**
     * Inscrit la réponse si l'orientation est encore proposée, en une seule instruction : deux réponses concurrentes
     * ne peuvent l'emporter toutes deux.
     *
     * @return le nombre d'orientations répondues, 0 ou 1
     */
    @Modifying
    @Query("""
            update OrientationDeDemandeJpa o
               set o.statut = :#{#reponse.statut()}, o.reponduePar = :#{#reponse.par()},
                   o.reponduA = :#{#reponse.le()}, o.motifReponse = :#{#reponse.motif()}
             where o.identifiant = :#{#reponse.orientation()} and o.etablissement = :#{#reponse.etablissement()}
               and o.statut = 'PROPOSEE'
            """)
    int repondre(@Param("reponse") Reponse reponse);
}
