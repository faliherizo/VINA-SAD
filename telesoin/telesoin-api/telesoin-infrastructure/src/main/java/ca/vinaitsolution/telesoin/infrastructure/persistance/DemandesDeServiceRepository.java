package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des demandes de services, consommé par {@link DepotDemandesJpa} et par les deux lectures étroites
 * {@link AutorisationsDesServicesJpa} et {@link RattachementsDeLUsagerJpa}.
 */
public interface DemandesDeServiceRepository extends JpaRepository<DemandeDeServiceJpa, UUID> {

    /**
     * Les demandes ouvertes de la portée, dans la catégorie de la file, le service et le territoire s'ils sont
     * nommés. Chaque catégorie a sa condition, inopérante pour les autres : la catégorie choisit une condition, jamais
     * un texte saisi.
     */
    String OUVERTES_DE_LA_FILE = """
             where d.etablissement = :#{#filtre.etablissement()}
               and d.nature not in ('FERMEE', 'REFUSEE', 'ANNULEE')
               and (:#{#filtre.toutesLesEquipes()} = true or d.equipeId in :#{#filtre.equipes()})
               and (:#{#filtre.categorie()} <> 'NOUVELLES' or d.nature = 'NOUVELLE')
               and (:#{#filtre.categorie()} <> 'URGENTES' or d.prioriteValeurId in :#{#filtre.urgentes()})
               and (:#{#filtre.categorie()} <> 'INCOMPLETES' or d.elementsManquants is not null)
               and (:#{#filtre.categorie()} <> 'ASSIGNEES' or d.intervenant is not null)
               and (:#{#filtre.categorie()} <> 'EN_ATTENTE' or d.nature = 'EN_ATTENTE')
               and (:#{#filtre.categorie()} <> 'ECHUES' or d.echeance < :#{#filtre.maintenant()})
               and (:#{#filtre.tousLesServices()} = true or d.serviceValeurId = :#{#filtre.service()})
               and (:#{#filtre.tousLesTerritoires()} = true or d.codeTerritoire = :#{#filtre.territoire()})
            """;

    /**
     * Ce que la file filtre en base : l'établissement, la portée d'équipes, la catégorie (son nom), les priorités
     * urgentes, l'instant de lecture, le service et le territoire. Une liste vide n'y entre jamais
     * ({@link ClauseInJamaisVide}); un service ou un territoire non nommé vaut « tous ».
     */
    record FiltreDeLaFile(String etablissement, boolean toutesLesEquipes, List<UUID> equipes, String categorie,
                          List<UUID> urgentes, Instant maintenant, Optional<UUID> serviceNomme,
                          Optional<String> territoireNomme) {

        public boolean tousLesServices() {
            return serviceNomme.isEmpty();
        }

        public UUID service() {
            return serviceNomme.orElse(ClauseInJamaisVide.AUCUN);
        }

        public boolean tousLesTerritoires() {
            return territoireNomme.isEmpty();
        }

        public String territoire() {
            return territoireNomme.orElse("");
        }
    }

    /** La nature et le service d'une demande : ce qu'elle autorise, sans rien lire d'autre. */
    record NatureEtService(String nature, UUID service) {
    }

    Optional<DemandeDeServiceJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

    List<DemandeDeServiceJpa> findByEtablissementAndUsagerIdOrderByRecueADescIdentifiantAsc(String etablissement,
                                                                                           UUID usager);

    boolean existsByIdentifiantAndEtablissementAndUsagerId(UUID identifiant, String etablissement, UUID usager);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.DemandesDeServiceRepository$NatureEtService(
                d.nature, d.serviceValeurId)
            from DemandeDeServiceJpa d where d.identifiant = :identifiant and d.etablissement = :etablissement
            """)
    Optional<NatureEtService> natureEtService(@Param("identifiant") UUID identifiant,
                                              @Param("etablissement") String etablissement);

    /**
     * Une page de la file : par le rang de la priorité — lu de l'attribut de sa valeur, 99 sans rang —, puis
     * l'échéance (sans échéance en dernier, par un {@code case} : SQL Server ignore {@code nulls last}), la réception
     * et l'identifiant. Le tri est total : une page ne répète ni ne saute aucune ligne, sur chaque SGBD.
     */
    @Query(value = "select d from DemandeDeServiceJpa d "
            + "left join ValeurReferentielJpa priorite on priorite.id = d.prioriteValeurId "
            + "left join priorite.attributs rang on key(rang) = :cleDuRang " + OUVERTES_DE_LA_FILE
            + " order by coalesce(cast(value(rang) as Integer), 99), case when d.echeance is null then 1 else 0 end, "
            + "d.echeance, d.recueA, d.identifiant",
            countQuery = "select count(d) from DemandeDeServiceJpa d " + OUVERTES_DE_LA_FILE)
    Page<DemandeDeServiceJpa> file(@Param("filtre") FiltreDeLaFile filtre, @Param("cleDuRang") String cleDuRang,
                                   Pageable page);

    /** Le nombre de demandes que la file compte sous ce filtre, calculé par la base. */
    @Query("select count(d) from DemandeDeServiceJpa d " + OUVERTES_DE_LA_FILE)
    long compter(@Param("filtre") FiltreDeLaFile filtre);
}
