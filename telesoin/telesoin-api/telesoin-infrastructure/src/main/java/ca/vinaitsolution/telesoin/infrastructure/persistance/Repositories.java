package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.parc.EtatAppareil;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.domain.tache.EtatTache;
import java.util.Collection;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Page;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.query.Param;

/**
 * Interfaces Spring Data du module. Elles ne sont pas des ports du domaine : ce sont des détails
 * d'infrastructure, consommés par les adaptateurs voisins qui, eux, implémentent les ports.
 */
public final class Repositories {

    /** Comptes d'accès. Interrogés hors contexte : l'authentification précède le contexte. */
    public interface RecuperationParQuestionsRepository
            extends JpaRepository<RecuperationParQuestionsJpa, String> {
    }

    public interface SecondFacteurRepository
            extends JpaRepository<SecondFacteurJpa, String> {
    }

    public interface CompteRepository extends JpaRepository<CompteJpa, String> {

        List<CompteJpa> findByEtablissementOrderByNomAffichageAsc(String etablissement);
    }



    private Repositories() {
    }

    public interface MesureRepository extends JpaRepository<MesureJpa, UUID> {

        @Query("""
                select m from MesureJpa m
                where m.usagerId = :usager and m.etablissement = :etablissement
                  and m.parametre = :parametre
                  and m.priseA >= :depuis and m.priseA <= :jusqua
                order by m.priseA asc
                """)
        List<MesureJpa> historique(@Param("usager") UUID usager,
                                   @Param("etablissement") String etablissement,
                                   @Param("parametre") Parametre parametre,
                                   @Param("depuis") Instant depuis,
                                   @Param("jusqua") Instant jusqua);

        List<MesureJpa> findByUsagerIdAndEtablissementOrderByPriseADesc(UUID usagerId,
                                                                       String etablissement,
                                                                       Limit limite);

        /** Page de l'export du dossier (ADR-0130) : ordre total, du plus ancien au plus récent. */
        List<MesureJpa> findByUsagerIdAndEtablissementOrderByPriseAAscIdAsc(UUID usagerId, String etablissement,
                                                                            Pageable page);
    }

    public interface MesureAttendueRepository extends JpaRepository<MesureAttendueJpa, UUID> {

        @Query("""
                select a from MesureAttendueJpa a
                where a.usagerId = :usager and a.parametre = :parametre
                  and a.statut in :statuts
                order by a.echeance asc
                """)
        List<MesureAttendueJpa> ouvertes(@Param("usager") UUID usager,
                                         @Param("parametre") Parametre parametre,
                                         @Param("statuts") List<StatutMesureAttendue> statuts);

        @Query("""
                select a from MesureAttendueJpa a
                where a.statut = :statut
                order by a.echeance asc
                """)
        List<MesureAttendueJpa> parStatut(@Param("statut") StatutMesureAttendue statut, Limit limite);

        List<MesureAttendueJpa> findByUsagerIdAndEtablissementAndParametreOrderByEcheanceDesc(
                UUID usagerId, String etablissement, Parametre parametre, Limit limite);

        List<MesureAttendueJpa> findByUsagerIdAndEtablissementOrderByEcheanceDesc(
                UUID usagerId, String etablissement, Limit limite);

        Optional<MesureAttendueJpa> findByIdAndEtablissement(UUID id, String etablissement);
    }

    /**
     * Synthèses d'aide à l'interprétation.
     *
     * <p>Le tri de la file en attente est appliqué en base : trier après avoir limité n'ordonnerait
     * que les dix lignes ramenées, et la synthèse la plus préoccupante pourrait n'y figurer pas.
     */
    // ------------------------------------------------------------------ Dossier de santé

    public interface ProblemeRepository extends JpaRepository<SanteJpa.ProblemeJpa, UUID> {

        Optional<SanteJpa.ProblemeJpa> findByIdentifiantAndEtablissement(UUID identifiant,
                                                                         String etablissement);

        List<SanteJpa.ProblemeJpa> findByEtablissementAndUsagerIdOrderByConstateADesc(
                String etablissement, UUID usagerId);
    }

    public interface AllergieRepository extends JpaRepository<SanteJpa.AllergieJpa, UUID> {

        Optional<SanteJpa.AllergieJpa> findByIdentifiantAndEtablissement(UUID identifiant,
                                                                         String etablissement);

        // La gravité est un attribut de la criticité, lu dans le référentiel (FONC-T03) : la base
        // ne sait plus l'ordonner. Les cas d'utilisation rangent la plus grave en tête; l'ordre
        // alphabétique ne sert qu'à rendre la lecture déterministe.
        List<SanteJpa.AllergieJpa> findByEtablissementAndUsagerIdOrderBySubstanceAsc(
                String etablissement, UUID usagerId);
    }

    public interface StatutAllergiqueRepository
            extends JpaRepository<SanteJpa.StatutAllergiqueJpa, UUID> {

        Optional<SanteJpa.StatutAllergiqueJpa> findByUsagerIdAndEtablissement(UUID usagerId,
                                                                              String etablissement);
    }

    public interface MedicationRepository extends JpaRepository<SanteJpa.MedicationJpa, UUID> {

        Optional<SanteJpa.MedicationJpa> findByIdentifiantAndEtablissement(UUID identifiant,
                                                                           String etablissement);

        List<SanteJpa.MedicationJpa> findByEtablissementAndUsagerIdOrderByDebutADesc(
                String etablissement, UUID usagerId);
    }

    public interface ConsultationRepository extends JpaRepository<SanteJpa.ConsultationJpa, UUID> {

        Optional<SanteJpa.ConsultationJpa> findByIdentifiantAndEtablissement(UUID identifiant,
                                                                             String etablissement);

        List<SanteJpa.ConsultationJpa> findByEtablissementAndUsagerIdOrderByRealiseeADesc(
                String etablissement, UUID usagerId, Limit limite);

        /** Page de l'export du dossier (ADR-0130) : ordre total, de la plus ancienne à la plus récente. */
        List<SanteJpa.ConsultationJpa> findByEtablissementAndUsagerIdOrderByRealiseeAAscIdentifiantAsc(
                String etablissement, UUID usagerId, Pageable page);
    }

    /**
     * Répertoire des produits — sans établissement, à dessein (AD-35).
     *
     * <p>La recherche porte sur la dénomination et sur le nom générique : une infirmière tape aussi
     * bien « Lopresor » que « métoprolol », et n'en trouver qu'un ferait ressaisir à la main un
     * produit pourtant répertorié.
     */
    public interface ProduitRepository extends JpaRepository<SanteJpa.ProduitJpa, String> {

        @Query("""
                select p from SanteJpa$ProduitJpa p
                where lower(p.denomination) like concat('%', :terme, '%')
                   or lower(p.nomGenerique) like concat('%', :terme, '%')
                order by p.actif desc, p.denomination asc
                """)
        List<SanteJpa.ProduitJpa> rechercher(@Param("terme") String terme, Limit limite);
    }

    /** Décision de l'usager sur l'aide automatisée — une ligne par usager. */
    public interface ConsentementAideRepository extends JpaRepository<ConsentementAideJpa, UUID> {

        Optional<ConsentementAideJpa> findByUsagerIdAndEtablissement(UUID usagerId,
                                                                     String etablissement);
    }

    public interface SyntheseRepository extends JpaRepository<SyntheseCliniqueJpa, UUID> {

        Optional<SyntheseCliniqueJpa> findByIdentifiantAndEtablissement(UUID identifiant,
                                                                        String etablissement);

        List<SyntheseCliniqueJpa> findByEtablissementAndUsagerIdOrderByRedigeeADesc(
                String etablissement, UUID usagerId, Limit limite);

        /** Page de l'export du dossier (ADR-0130) : ordre total, de la plus ancienne à la plus récente. */
        List<SyntheseCliniqueJpa> findByEtablissementAndUsagerIdOrderByRedigeeAAscIdentifiantAsc(
                String etablissement, UUID usagerId, Pageable page);

        /*
         * Le niveau est stocké en texte : un tri sur la colonne serait alphabétique. Le rang explicite
         * reprend la gravité de NiveauDePreoccupation (vérifié par FilesParGraviteSurPostgresTest).
         * Portée d'équipe (FONC-T01) : l'usager doit avoir un épisode ouvert dont l'équipe responsable
         * est l'une des équipes données — la même règle que le dossier de télésuivi.
         */
        @Query("""
                select s from SyntheseCliniqueJpa s
                where s.etablissement = :etablissement and s.revueStatut is null
                  and (:limitee = false or exists (
                       select e.id from EpisodeSuiviJpa e
                       where e.usagerId = s.usagerId and e.etablissement = s.etablissement
                         and e.etat in (ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi.ACTIF,
                                        ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi.SUSPENDU)
                         and e.equipeId in :equipes))
                order by case s.niveau
                           when ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation.A_EVALUER_SANS_DELAI then 3
                           when ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation.A_EVALUER then 2
                           when ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation.A_SURVEILLER then 1
                           else 0 end desc,
                         s.redigeeA desc
                """)
        List<SyntheseCliniqueJpa> enAttenteDeRevue(@Param("etablissement") String etablissement,
                                                   @Param("limitee") boolean limitee,
                                                   @Param("equipes") Collection<UUID> equipes,
                                                   Limit limite);
    }

    /**
     * Historiques en ajout seul (FONC-T02) : leurs lignes ne sont écrites que par ce port, une fois,
     * jamais par cascade depuis leur parent — une cascade réécrivait toute la collection. Il n'offre
     * que l'insertion : ni suppression, ni lecture qui inviterait à modifier une ligne relue.
     */
    @NoRepositoryBean
    public interface AjoutSeul<T> extends org.springframework.data.repository.Repository<T, UUID> {

        <S extends T> S save(S ligne);
    }

    public interface ObservationDeSyntheseRepository extends AjoutSeul<SyntheseCliniqueJpa.ObservationJpa> {
    }

    public interface PisteDeSyntheseRepository extends AjoutSeul<SyntheseCliniqueJpa.PisteJpa> {
    }

    public interface RecommandationDeSyntheseRepository
            extends AjoutSeul<SyntheseCliniqueJpa.RecommandationJpa> {
    }

    public interface TransitionAlerteRepository extends AjoutSeul<TransitionAlerteJpa> {
    }

    public interface TransitionSuiviRepository extends AjoutSeul<TransitionSuiviJpa> {
    }

    public interface AlerteRepository extends JpaRepository<AlerteJpa, UUID> {

        Optional<AlerteJpa> findByIdAndEtablissement(UUID id, String etablissement);

        // Le tri est appliqué en base : trier après pagination n'ordonnerait que la page.
        // Le niveau est stocké en texte : « order by a.niveau » triait par ordre alphabétique
        // (VIGILANCE, URGENTE, INFORMATION, CRITIQUE) et les alertes critiques sortaient en
        // dernier. Le rang reprend la priorité de NiveauAlerte; un test sur PostgreSQL vérifie
        // que la file suit cette priorité pour chaque niveau.
        @Query("""
                select a from AlerteJpa a
                where a.etablissement = :etablissement and a.etat <> ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte.FERMEE
                  and (:filtrerParNiveau = false or a.niveau in :niveaux)
                  and (:limitee = false or a.equipeId in :equipes)
                order by case a.niveau
                           when ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte.CRITIQUE then 4
                           when ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte.URGENTE then 3
                           when ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte.VIGILANCE then 2
                           else 1 end desc,
                         a.genereeA asc
                """)
        Page<AlerteJpa> fileOuverte(@Param("etablissement") String etablissement,
                                    @Param("filtrerParNiveau") boolean filtrerParNiveau,
                                    @Param("niveaux") Collection<NiveauAlerte> niveaux,
                                    @Param("limitee") boolean limitee,
                                    @Param("equipes") Collection<UUID> equipes,
                                    Pageable pagination);

        @Query("""
                select count(a) from AlerteJpa a
                where a.etablissement = :etablissement and a.etat <> ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte.FERMEE
                  and (:limitee = false or a.equipeId in :equipes)
                """)
        long compterOuvertes(@Param("etablissement") String etablissement, @Param("limitee") boolean limitee,
                             @Param("equipes") Collection<UUID> equipes);

        @Query("""
                select count(a) from AlerteJpa a
                where a.etablissement = :etablissement and a.etat <> ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte.FERMEE
                  and a.niveau in (ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte.URGENTE,
                                   ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte.CRITIQUE)
                  and (:limitee = false or a.equipeId in :equipes)
                """)
        long compterPrioritaires(@Param("etablissement") String etablissement, @Param("limitee") boolean limitee,
                                 @Param("equipes") Collection<UUID> equipes);

        @Query("""
                select count(a) from AlerteJpa a
                where a.etablissement = :etablissement
                  and a.etat = ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte.GENEREE
                  and (:limitee = false or a.equipeId in :equipes)
                """)
        long compterNonConsultees(@Param("etablissement") String etablissement, @Param("limitee") boolean limitee,
                                  @Param("equipes") Collection<UUID> equipes);

        @Query("""
                select min(a.genereeA) from AlerteJpa a
                where a.etablissement = :etablissement and a.etat <> ca.vinaitsolution.telesoin.domain.alerte.EtatAlerte.FERMEE
                  and (:limitee = false or a.equipeId in :equipes)
                """)
        Instant plusAnciennementGenereeA(@Param("etablissement") String etablissement,
                                         @Param("limitee") boolean limitee,
                                         @Param("equipes") Collection<UUID> equipes);

        List<AlerteJpa> findByUsagerIdAndEtablissementOrderByGenereeADesc(UUID usagerId,
                                                                         String etablissement,
                                                                         Limit limite);

        /** Page de l'export du dossier (ADR-0130) : ordre total, de la plus ancienne à la plus récente. */
        List<AlerteJpa> findByUsagerIdAndEtablissementOrderByGenereeAAscIdAsc(UUID usagerId, String etablissement,
                                                                              Pageable page);
    }

    public interface EpisodeSuiviRepository extends JpaRepository<EpisodeSuiviJpa, UUID> {

        Optional<EpisodeSuiviJpa> findByIdAndEtablissement(UUID id, String etablissement);

        /** US-645 : le dernier épisode clos d'un usager dans l'établissement, pour le compte du portail. */
        Optional<EpisodeSuiviJpa> findFirstByUsagerIdAndEtablissementAndClotureAIsNotNullOrderByClotureADescIdAsc(
                UUID usager, String etablissement);

        @Query("""
                select e from EpisodeSuiviJpa e
                where e.usagerId = :usager
                  and e.etat in (ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi.ACTIF,
                                 ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi.SUSPENDU)
                """)
        Optional<EpisodeSuiviJpa> episodeOuvert(@Param("usager") UUID usager);

        @Query("""
                select e from EpisodeSuiviJpa e
                where e.usagerId = :usager and e.etablissement = :etablissement
                  and e.etat in (ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi.ACTIF,
                                 ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi.SUSPENDU)
                """)
        Optional<EpisodeSuiviJpa> episodeOuvertDe(@Param("usager") UUID usager,
                                                  @Param("etablissement") String etablissement);

        /**
         * Cohorte filtrée et paginée. Chaque critère absent neutralise sa propre clause : une seule
         * requête sert tous les filtrages, plutôt qu'une combinatoire de méthodes.
         *
         * <p>Aucun paramètre n'est jamais lié à {@code null} : PostgreSQL refuse d'inférer le type
         * d'un paramètre nul placé dans une fonction et rejette la requête entière. Un critère
         * absent est donc exprimé par une valeur neutre — un motif « tout » et un drapeau faux —
         * plutôt que par un {@code null}.
         */
        @Query("""
                select e from EpisodeSuiviJpa e
                where e.etablissement = :etablissement
                  and (:filtrerParEtat = false or e.etat in :etats)
                  and (:protocole is null or e.codeProtocole = :protocole)
                  and (lower(e.codeProtocole) like :motif
                       or lower(cast(e.usagerId as string)) like :motif
                       or (:rechercheParIdentifiant = true and e.usagerId = :usagerExact)
                       or (:rechercheParNom = true and e.usagerId in :usagersNommes))
                  and (:limitee = false or e.equipeId in :equipes)
                order by e.activeA desc
                """)
        Page<EpisodeSuiviJpa> cohorte(@Param("etablissement") String etablissement,
                                      @Param("filtrerParEtat") boolean filtrerParEtat,
                                      @Param("etats") Collection<EtatSuivi> etats,
                                      @Param("protocole") String protocole,
                                      @Param("motif") String motif,
                                      @Param("rechercheParIdentifiant") boolean rechercheParIdentifiant,
                                      @Param("usagerExact") java.util.UUID usagerExact,
                                      @Param("rechercheParNom") boolean rechercheParNom,
                                      @Param("usagersNommes") Collection<UUID> usagersNommes,
                                      @Param("limitee") boolean limitee,
                                      @Param("equipes") Collection<UUID> equipes,
                                      Pageable pagination);

        @Query("""
                select count(distinct e.usagerId) from EpisodeSuiviJpa e
                where e.etablissement = :etablissement
                """)
        long compterUsagersUniques(@Param("etablissement") String etablissement);

        long countByEtablissementAndEtat(String etablissement, EtatSuivi etat);
    }

    public interface JeuDeSeuilsRepository extends JpaRepository<JeuDeSeuilsJpa, UUID> {

        @Query("""
                select j from JeuDeSeuilsJpa j
                where j.usagerId = :usager and j.entreeEnVigueur <= :aLaDate
                order by j.entreeEnVigueur desc, j.numeroVersion desc
                """)
        List<JeuDeSeuilsJpa> versionsAvant(@Param("usager") UUID usager,
                                           @Param("aLaDate") Instant aLaDate, Limit limite);
    }

    public interface RegleAlerteRepository extends JpaRepository<RegleAlerteJpa, UUID> {

        List<RegleAlerteJpa> findByCodeProtocoleAndVersionProtocole(String codeProtocole,
                                                                    int versionProtocole);
    }

    public interface ProtocoleBrouillonRepository
            extends JpaRepository<ProtocoleBrouillonJpa, String> {

        Optional<ProtocoleBrouillonJpa> findByCodeAndEtablissement(String code, String etablissement);

        Page<ProtocoleBrouillonJpa> findByEtablissementOrderByModifieADesc(String etablissement,
                                                                          Pageable pagination);
    }

    public interface ProtocoleVersionRepository extends JpaRepository<ProtocoleVersionJpa, UUID> {

        List<ProtocoleVersionJpa> findByCodeAndEtablissementOrderByNumeroVersionDesc(
                String code, String etablissement);

        Optional<ProtocoleVersionJpa> findByCodeAndNumeroVersionAndEtablissement(
                String code, int numeroVersion, String etablissement);

        @Query("""
                select max(v.numeroVersion) from ProtocoleVersionJpa v
                where v.code = :code and v.etablissement = :etablissement
                """)
        Optional<Integer> dernierNumero(@Param("code") String code,
                                        @Param("etablissement") String etablissement);
    }

    public interface MessageRepository extends JpaRepository<MessageJpa, UUID> {

        Page<MessageJpa> findByUsagerIdAndEtablissementOrderByEnvoyeADesc(UUID usagerId,
                                                                          String etablissement,
                                                                          Pageable pagination);

        List<MessageJpa> findByUsagerIdAndEtablissementAndLuAIsNull(UUID usagerId,
                                                                    String etablissement);

        Optional<MessageJpa> findByIdAndEtablissement(UUID id, String etablissement);

        /**
         * Un fil par usager, avec ce qui reste à lire pour un lecteur donné.
         *
         * <p>Le compte de non-lus exclut les messages du lecteur lui-même : écrire à quelqu'un ne
         * doit pas faire apparaître une pastille sur son propre écran. Il ne retient que les titres
         * d'auteur de l'autre côté du fil ({@code aLire}, US-633).
         *
         * <p>L'agrégation est faite en base. La ramener en mémoire supposerait de charger toute la
         * correspondance de l'établissement pour afficher un chiffre.
         */
        @Query("""
                select m.usagerId as usagerId,
                       max(m.envoyeA) as dernierMessageA,
                       sum(case when m.luA is null and m.auteur <> :lecteur and m.roleAuteur in :aLire
                                then 1 else 0 end) as nonLus
                from MessageJpa m
                where m.etablissement = :etablissement
                  and (:limitee = false or exists (
                       select e.id from EpisodeSuiviJpa e
                       where e.usagerId = m.usagerId and e.etablissement = m.etablissement
                         and e.etat in (ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi.ACTIF,
                                        ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi.SUSPENDU)
                         and e.equipeId in :equipes))
                group by m.usagerId
                order by max(m.envoyeA) desc
                """)
        List<ResumeDeFil> resumerLesFils(@Param("etablissement") String etablissement,
                                         @Param("lecteur") String lecteur,
                                         @Param("aLire") Collection<ca.vinaitsolution.telesoin.domain.communication.Message.RoleAuteur> aLire,
                                         @Param("limitee") boolean limitee,
                                         @Param("equipes") Collection<UUID> equipes, Limit limite);

        /** Projection de l'agrégation ci-dessus. */
        interface ResumeDeFil {
            UUID getUsagerId();

            Instant getDernierMessageA();

            long getNonLus();
        }

        /** Dernier message d'un fil — son auteur et son contenu servent d'aperçu. */
        Optional<MessageJpa> findFirstByUsagerIdAndEtablissementOrderByEnvoyeADesc(
                UUID usagerId, String etablissement);
    }

    public interface EnvoiNotificationRepository extends JpaRepository<EnvoiNotificationJpa, UUID> {

        @Query("""
                select e.occurrenceId from EnvoiNotificationJpa e
                where e.usagerId = :usager and e.emisA >= :depuis and e.occurrenceId is not null
                  and e.remis = true
                """)
        List<UUID> occurrencesRappelees(@Param("usager") UUID usager,
                                        @Param("depuis") Instant depuis);
    }

    public interface AppareilRepository extends JpaRepository<AppareilJpa, String> {

        Optional<AppareilJpa> findByNumeroDeSerieAndEtablissement(String numeroDeSerie,
                                                                  String etablissement);

        List<AppareilJpa> findByUsagerCourantAndEtablissement(UUID usagerCourant, String etablissement);

        @Query("""
                select a from AppareilJpa a
                where a.etablissement = :etablissement
                  and (:filtrerParEtat = false or a.etat = :etat)
                  and (:filtrerParFamille = false or a.famille = :famille)
                order by a.famille asc, a.numeroDeSerie asc
                """)
        Page<AppareilJpa> inventaire(@Param("etablissement") String etablissement,
                                     @Param("filtrerParEtat") boolean filtrerParEtat,
                                     @Param("etat") EtatAppareil etat,
                                     @Param("filtrerParFamille") boolean filtrerParFamille,
                                     @Param("famille") FamilleAppareil famille,
                                     Pageable pagination);

        long countByEtablissement(String etablissement);

        long countByEtablissementAndEtat(String etablissement, EtatAppareil etat);

        @Query("""
                select count(a) from AppareilJpa a
                where a.etablissement = :etablissement
                  and a.etat in (ca.vinaitsolution.telesoin.domain.parc.EtatAppareil.ATTRIBUE,
                                 ca.vinaitsolution.telesoin.domain.parc.EtatAppareil.ACTIF)
                """)
        long compterChezLesUsagers(@Param("etablissement") String etablissement);

        @Query("""
                select count(a) from AppareilJpa a
                where a.etablissement = :etablissement
                  and a.etat in (ca.vinaitsolution.telesoin.domain.parc.EtatAppareil.EN_DEFAUT,
                                 ca.vinaitsolution.telesoin.domain.parc.EtatAppareil.EN_REPARATION,
                                 ca.vinaitsolution.telesoin.domain.parc.EtatAppareil.PERDU)
                """)
        long compterIndisponibles(@Param("etablissement") String etablissement);

        @Query("""
                select coalesce(sum(a.reattributions), 0) from AppareilJpa a
                where a.etablissement = :etablissement
                """)
        long totalDesReattributions(@Param("etablissement") String etablissement);
    }

    public interface JournalRepository extends JpaRepository<EntreeJournalJpa, UUID> {

        // Agrégations exécutées en base : ramener un million de lignes pour les compter en mémoire
        // ferait tomber le serveur au moment précis où l'équipe d'évaluation en a besoin.
        // Les actes versés par la plateforme (provenance renseignée, DYN-SA-09) n'y entrent pas :
        // ils disent ce que l'exploitation a fait, non comment l'établissement utilise l'outil.
        @Query("""
                select count(distinct j.auteur) from EntreeJournalJpa j
                where j.etablissement = :etablissement and j.acte in :actesCliniques
                  and j.reussi = true and j.survenuA between :depuis and :jusqua
                  and j.provenance is null
                """)
        long compterAuteursActifs(@Param("etablissement") String etablissement,
                                  @Param("actesCliniques") Collection<ActeJournalise> actesCliniques,
                                  @Param("depuis") Instant depuis, @Param("jusqua") Instant jusqua);

        @Query("""
                select j.acte, count(j) from EntreeJournalJpa j
                where j.etablissement = :etablissement and j.survenuA between :depuis and :jusqua
                  and j.provenance is null
                group by j.acte
                """)
        List<Object[]> repartitionParActe(@Param("etablissement") String etablissement,
                                          @Param("depuis") Instant depuis,
                                          @Param("jusqua") Instant jusqua);

        @Query("""
                select j.auteur,
                       sum(case when j.acte in :actesCliniques and j.reussi = true then 1 else 0 end),
                       count(j)
                from EntreeJournalJpa j
                where j.etablissement = :etablissement and j.survenuA between :depuis and :jusqua
                  and j.provenance is null
                group by j.auteur
                order by 2 desc, 3 desc
                """)
        List<Object[]> actesParAuteur(@Param("etablissement") String etablissement,
                                      @Param("actesCliniques") Collection<ActeJournalise> actesCliniques,
                                      @Param("depuis") Instant depuis, @Param("jusqua") Instant jusqua,
                                      Pageable pagination);

        @Query("""
                select j from EntreeJournalJpa j
                where j.etablissement = :etablissement and j.survenuA between :depuis and :jusqua
                order by j.survenuA desc
                """)
        Page<EntreeJournalJpa> consulter(@Param("etablissement") String etablissement,
                                         @Param("depuis") Instant depuis,
                                         @Param("jusqua") Instant jusqua, Pageable pagination);

        // ADR-0013 : la chaîne se relit par rang croissant, par lots (index unique etablissement, rang).
        @Query("""
                select j from EntreeJournalJpa j
                where j.etablissement = :etablissement and j.rang > :apres
                order by j.rang
                """)
        List<EntreeJournalJpa> maillons(@Param("etablissement") String etablissement,
                                        @Param("apres") long apres, Pageable limite);

        @Query("select count(j) from EntreeJournalJpa j where j.etablissement = :etablissement and j.rang is null")
        long compterNonScellees(@Param("etablissement") String etablissement);
    }

    /** ADR-0013 — tête de la chaîne d'empreintes, une ligne par établissement. */
    public interface TeteDeChaineRepository extends JpaRepository<TeteDeChaineJpa, String> {

        // L'amorce, un upsert natif, est rédigée par le dialecte du SGBD : AmorceDeLaTeteDeChaineJdbc (ADR-0226).

        // Verrou exclusif : les actes d'un même établissement se scellent l'un après l'autre.
        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("select t from TeteDeChaineJpa t where t.etablissement = :etablissement")
        Optional<TeteDeChaineJpa> verrouiller(@Param("etablissement") String etablissement);
    }

    public interface ConsentementRepository extends JpaRepository<ConsentementJpa, UUID> {

        Optional<ConsentementJpa> findByIdAndEtablissement(UUID id, String etablissement);

        List<ConsentementJpa> findByUsagerIdAndEtablissementOrderByAccordeADesc(UUID usagerId,
                                                                                String etablissement);

        List<ConsentementJpa> findByBeneficiaire(String beneficiaire);
    }

    public interface QuestionnaireRepository extends JpaRepository<QuestionnaireJpa, UUID> {

        /**
         * Versions applicables à une date, celles de l'établissement d'abord : une version qu'il a
         * publiée prime sur celle du catalogue commun; jamais celle d'un autre établissement.
         */
        @Query("""
                select q from QuestionnaireJpa q
                where q.code = :code and q.entreeEnVigueur <= :aLaDate
                  and (q.etablissement = :etablissement or q.etablissement is null)
                order by case when q.etablissement is null then 1 else 0 end,
                         q.entreeEnVigueur desc, q.numeroVersion desc
                """)
        List<QuestionnaireJpa> versionsAvant(@Param("etablissement") String etablissement,
                                             @Param("code") String code,
                                             @Param("aLaDate") Instant aLaDate, Limit limite);

        /** Une version par son numéro, celle de l'établissement avant celle du catalogue commun. */
        @Query("""
                select q from QuestionnaireJpa q
                where q.code = :code and q.numeroVersion = :numero
                  and (q.etablissement = :etablissement or q.etablissement is null)
                order by case when q.etablissement is null then 1 else 0 end
                """)
        List<QuestionnaireJpa> parNumero(@Param("etablissement") String etablissement,
                                         @Param("code") String code, @Param("numero") int numero, Limit limite);

        /** Toutes les versions visibles d'un établissement, la plus récente d'abord par code. */
        @Query("""
                select q from QuestionnaireJpa q
                where q.entreeEnVigueur <= :aLaDate
                  and (q.etablissement = :etablissement or q.etablissement is null)
                order by q.code, case when q.etablissement is null then 1 else 0 end,
                         q.entreeEnVigueur desc, q.numeroVersion desc
                """)
        List<QuestionnaireJpa> visiblesAvant(@Param("etablissement") String etablissement,
                                             @Param("aLaDate") Instant aLaDate);

        /** Historique d'un code, la plus récente d'abord — catalogue commun compris. */
        @Query("""
                select q from QuestionnaireJpa q
                where q.code = :code and (q.etablissement = :etablissement or q.etablissement is null)
                order by q.numeroVersion desc
                """)
        List<QuestionnaireJpa> historique(@Param("etablissement") String etablissement,
                                          @Param("code") String code, Limit limite);
    }

    public interface QuestionnaireProtocoleRepository
            extends JpaRepository<QuestionnaireProtocoleJpa, UUID> {

        List<QuestionnaireProtocoleJpa> findByCodeProtocoleAndVersionProtocole(String codeProtocole,
                                                                               int versionProtocole);
    }

    public interface ReponseQuestionnaireRepository
            extends JpaRepository<ReponseQuestionnaireJpa, UUID> {

        List<ReponseQuestionnaireJpa> findByUsagerIdAndEtablissementOrderByRepondueADesc(
                UUID usagerId, String etablissement, Limit limite);
    }

    // --- Lot G : organisation, questionnaires éditables, contenu éducatif, interventions,
    // --- tâches et rapports.

    public interface TerritoireRepository extends JpaRepository<TerritoireJpa, TerritoireJpa.Cle> {

        List<TerritoireJpa> findByEtablissementOrderByLibelleAsc(String etablissement);

        Optional<TerritoireJpa> findByCodeAndEtablissement(String code, String etablissement);
    }

    public interface PointDeServiceRepository
            extends JpaRepository<PointDeServiceJpa, TerritoireJpa.Cle> {

        List<PointDeServiceJpa> findByEtablissementOrderByLibelleAsc(String etablissement);

        List<PointDeServiceJpa> findByEtablissementAndCodeTerritoireOrderByLibelleAsc(
                String etablissement, String codeTerritoire);

        Optional<PointDeServiceJpa> findByCodeAndEtablissement(String code, String etablissement);
    }

    public interface EquipeRepository extends JpaRepository<EquipeJpa, UUID> {

        List<EquipeJpa> findByEtablissementOrderByLibelleAsc(String etablissement);

        List<EquipeJpa> findByEtablissementAndCodePointDeServiceOrderByLibelleAsc(
                String etablissement, String codePointDeService);

        Optional<EquipeJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

        @Query("""
                select e from EquipeJpa e join e.membres m
                where e.etablissement = :etablissement and m = :membre
                order by e.libelle asc
                """)
        List<EquipeJpa> desMembres(@Param("etablissement") String etablissement,
                                   @Param("membre") String membre);
    }

    public interface QuestionnaireBrouillonRepository
            extends JpaRepository<QuestionnaireBrouillonJpa, TerritoireJpa.Cle> {

        Optional<QuestionnaireBrouillonJpa> findByCodeAndEtablissement(String code,
                                                                       String etablissement);

        Page<QuestionnaireBrouillonJpa> findByEtablissementOrderByCodeAsc(String etablissement,
                                                                          Pageable pageable);
    }

    public interface FicheEducativeRepository
            extends JpaRepository<FicheEducativeJpa, FicheEducativeJpa.Cle> {

        Optional<FicheEducativeJpa> findByCodeAndNumeroVersionAndEtablissement(String code,
                                                                               int numeroVersion,
                                                                               String etablissement);

        @Query("""
                select f from FicheEducativeJpa f
                where f.code = :code and f.etablissement = :etablissement
                order by f.numeroVersion desc
                """)
        List<FicheEducativeJpa> versionsDescendantes(@Param("code") String code,
                                                     @Param("etablissement") String etablissement,
                                                     Limit limite);

        @Query("""
                select f from FicheEducativeJpa f
                where f.etablissement = :etablissement
                  and f.numeroVersion = (select max(g.numeroVersion) from FicheEducativeJpa g
                                          where g.code = f.code and g.etablissement = f.etablissement)
                order by f.titre asc
                """)
        Page<FicheEducativeJpa> versionsCourantes(@Param("etablissement") String etablissement,
                                                  Pageable pageable);
    }

    public interface RemiseFicheRepository extends JpaRepository<RemiseFicheJpa, UUID> {

        List<RemiseFicheJpa> findByUsagerIdAndEtablissementOrderByRemiseADesc(UUID usagerId,
                                                                              String etablissement);

        Optional<RemiseFicheJpa> findByIdentifiantAndEtablissement(UUID identifiant,
                                                                    String etablissement);
    }

    public interface NoteInterventionRepository extends JpaRepository<NoteInterventionJpa, UUID> {

        Page<NoteInterventionJpa> findByUsagerIdAndEtablissementOrderByRealiseeADesc(
                UUID usagerId, String etablissement, Pageable pageable);

        Optional<NoteInterventionJpa> findByIdentifiantAndEtablissement(UUID identifiant,
                                                                         String etablissement);

        @Query("""
                select count(n), coalesce(sum(n.dureeMinutes), 0), count(distinct n.usagerId)
                from NoteInterventionJpa n
                where n.etablissement = :etablissement
                  and n.realiseeA >= :debut and n.realiseeA < :fin
                """)
        List<Object[]> charge(@Param("etablissement") String etablissement,
                              @Param("debut") Instant debut, @Param("fin") Instant fin);
    }

    public interface TacheRepository extends JpaRepository<TacheJpa, UUID> {

        Optional<TacheJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

        /**
         * File des tâches. Les filtres facultatifs sont neutralisés par un drapeau plutôt que par un
         * paramètre nul : PostgreSQL refuse de typer un paramètre nul dans une comparaison, défaut
         * que H2 laisse passer — il a déjà coûté une régression sur la recherche de cohorte.
         */
        @Query("""
                select t from TacheJpa t
                where t.etablissement = :etablissement
                  and (:sansFiltreEtat = true or t.etat = :etat)
                  and (:sansFiltreUsager = true or t.usagerId = :usager)
                  and (:sansFiltreAssigne = true or t.assigneA = :assigneA)
                  and (:seulementEnRetard = false
                       or (t.echeance < :maintenant and t.etat in ('A_FAIRE', 'EN_COURS')))
                  and (:limitee = false or t.equipeAssignee in :equipes)
                order by t.echeance asc
                """)
        Page<TacheJpa> file(@Param("etablissement") String etablissement,
                            @Param("sansFiltreEtat") boolean sansFiltreEtat,
                            @Param("etat") EtatTache etat,
                            @Param("sansFiltreUsager") boolean sansFiltreUsager,
                            @Param("usager") UUID usager,
                            @Param("sansFiltreAssigne") boolean sansFiltreAssigne,
                            @Param("assigneA") String assigneA,
                            @Param("seulementEnRetard") boolean seulementEnRetard,
                            @Param("maintenant") Instant maintenant,
                            @Param("limitee") boolean limitee,
                            @Param("equipes") Collection<UUID> equipes, Pageable pageable);

        @Query("""
                select t from TacheJpa t
                where t.etablissement = :etablissement and t.faitDeclencheur = :fait
                  and t.etat in ('A_FAIRE', 'EN_COURS')
                """)
        List<TacheJpa> ouvertesPourLeFait(@Param("etablissement") String etablissement,
                                          @Param("fait") UUID fait);

        @Query("""
                select count(t) from TacheJpa t
                where t.etablissement = :etablissement and t.etat in ('A_FAIRE', 'EN_COURS')
                  and (:limitee = false or t.equipeAssignee in :equipes)
                """)
        long compterOuvertes(@Param("etablissement") String etablissement, @Param("limitee") boolean limitee,
                             @Param("equipes") Collection<UUID> equipes);

        @Query("""
                select count(t) from TacheJpa t
                where t.etablissement = :etablissement and t.echeance < :maintenant
                  and t.etat in ('A_FAIRE', 'EN_COURS')
                  and (:limitee = false or t.equipeAssignee in :equipes)
                """)
        long compterEnRetard(@Param("etablissement") String etablissement,
                             @Param("maintenant") Instant maintenant, @Param("limitee") boolean limitee,
                             @Param("equipes") Collection<UUID> equipes);

        @Query("""
                select count(t) from TacheJpa t
                where t.etablissement = :etablissement and t.etat = 'FAITE'
                  and t.clotureeA >= :depuis
                  and (:limitee = false or t.equipeAssignee in :equipes)
                """)
        long compterFaitesDepuis(@Param("etablissement") String etablissement,
                                 @Param("depuis") Instant depuis, @Param("limitee") boolean limitee,
                                 @Param("equipes") Collection<UUID> equipes);

        /**
         * Les tâches ouvertes de la file que la personne n'a encore jamais ouvertes (US-632) : même portée que
         * {@link #compterOuvertes}, moins celles qui ont une consultation à son nom.
         */
        @Query("""
                select count(t) from TacheJpa t
                where t.etablissement = :etablissement and t.etat in ('A_FAIRE', 'EN_COURS')
                  and (:limitee = false or t.equipeAssignee in :equipes)
                  and not exists (select c.tache from ConsultationDeTacheJpa c
                                  where c.tache = t.identifiant and c.personne = :personne)
                """)
        long compterAVoir(@Param("etablissement") String etablissement, @Param("personne") String personne,
                          @Param("limitee") boolean limitee, @Param("equipes") Collection<UUID> equipes);
    }

    /** Les premières ouvertures des tâches, par personne (US-632). */
    public interface ConsultationDeTacheRepository
            extends JpaRepository<ConsultationDeTacheJpa, ConsultationDeTacheJpa.Cle> {

        @Query("""
                select c.tache from ConsultationDeTacheJpa c
                where c.etablissement = :etablissement and c.personne = :personne and c.tache in :taches
                """)
        List<UUID> consulteesParmi(@Param("etablissement") String etablissement,
                                   @Param("personne") String personne, @Param("taches") Collection<UUID> taches);
    }

    /**
     * Historique des transitions des tâches (DYN-08), en ajout seul : insertion et relecture d'une
     * entité immuable, rien d'autre.
     */
    public interface TransitionDeTacheRepository extends AjoutSeul<TransitionDeTacheJpa> {

        /** Les lignes déjà consignées, dans l'ordre : ce que l'enregistrement n'a pas à réécrire. */
        @Query("select t.identifiant from TransitionDeTacheJpa t where t.tacheId = :tache order by t.rang")
        List<UUID> consignees(@Param("tache") UUID tache);

        @Query("""
                select t from TransitionDeTacheJpa t
                where t.tacheId = :tache and t.etablissement = :etablissement
                order by t.rang
                """)
        List<TransitionDeTacheJpa> historique(@Param("tache") UUID tache,
                                              @Param("etablissement") String etablissement);
    }

    /**
     * Requêtes d'agrégation des rapports (AD-26).
     *
     * <p>Elles relisent les mêmes tables de faits que l'extraction. Aucun agrégat n'est stocké : un
     * chiffre affiché ne peut donc pas diverger du fichier remis à l'équipe d'évaluation.
     */
    public interface RapportRepository extends JpaRepository<NoteInterventionJpa, UUID> {

        @Query("""
                select coalesce(cast(e.equipeId as string), 'SANS_EQUIPE'), v.code, count(n),
                       coalesce(sum(n.dureeMinutes), 0), count(distinct n.usagerId)
                from NoteInterventionJpa n, EpisodeSuiviJpa e, ValeurReferentielJpa v
                where n.usagerId = e.usagerId and n.etablissement = e.etablissement
                  and v.id = n.typeValeurId
                  and n.etablissement = :etablissement
                  and n.realiseeA >= :debut and n.realiseeA < :fin
                group by e.equipeId, v.code
                order by count(n) desc
                """)
        List<Object[]> activiteClinique(@Param("etablissement") String etablissement,
                                        @Param("debut") Instant debut, @Param("fin") Instant fin);

        @Query("""
                select e.codeProtocole, o.statut, count(o)
                from MesureAttendueJpa o, EpisodeSuiviJpa e
                where o.usagerId = e.usagerId and o.etablissement = e.etablissement
                  and o.etablissement = :etablissement
                  and o.echeance >= :debut and o.echeance < :fin
                group by e.codeProtocole, o.statut
                order by e.codeProtocole asc
                """)
        List<Object[]> adhesion(@Param("etablissement") String etablissement,
                                @Param("debut") Instant debut, @Param("fin") Instant fin);

        @Query("""
                select a.niveau, count(a),
                       sum(case when a.priseEnChargeA is not null then 1 else 0 end),
                       sum(case when a.fauxPositif = true then 1 else 0 end)
                from AlerteJpa a
                where a.etablissement = :etablissement
                  and a.genereeA >= :debut and a.genereeA < :fin
                group by a.niveau
                """)
        List<Object[]> alertesParNiveau(@Param("etablissement") String etablissement,
                                        @Param("debut") Instant debut, @Param("fin") Instant fin);

        /** Délais individuels de prise en charge : la médiane se calcule ensuite, hors base. */
        @Query("""
                select a.niveau, a.genereeA, a.priseEnChargeA
                from AlerteJpa a
                where a.etablissement = :etablissement
                  and a.genereeA >= :debut and a.genereeA < :fin
                  and a.priseEnChargeA is not null
                """)
        List<Object[]> delaisDePriseEnCharge(@Param("etablissement") String etablissement,
                                             @Param("debut") Instant debut,
                                             @Param("fin") Instant fin);

        @Query("""
                select p.famille, p.etat, count(p), coalesce(sum(p.reattributions), 0)
                from AppareilJpa p
                where p.etablissement = :etablissement
                group by p.famille, p.etat
                order by p.famille asc, p.etat asc
                """)
        List<Object[]> parc(@Param("etablissement") String etablissement);

        @Query("""
                select j.acte, count(j), count(distinct j.auteur)
                from EntreeJournalJpa j
                where j.etablissement = :etablissement
                  and j.survenuA >= :debut and j.survenuA < :fin
                group by j.acte
                order by count(j) desc
                """)
        List<Object[]> utilisation(@Param("etablissement") String etablissement,
                                   @Param("debut") Instant debut, @Param("fin") Instant fin);
    }

    // --- Objets connectés — section 9 de l'avis.

    public interface AppairageAppareilRepository extends JpaRepository<AppairageAppareilJpa, UUID> {

        /**
         * Appairage actif d'un appareil, sans filtre d'établissement.
         *
         * <p>L'ingestion ne dispose d'aucune identité : c'est un appareil qui parle. L'établissement
         * est donc déduit de l'appairage trouvé, jamais fourni par l'appelant — qui pourrait sinon
         * le choisir et écrire au dossier de n'importe quel usager.
         */
        @Query("""
                select a from AppairageAppareilJpa a
                where a.numeroDeSerie = :numero and a.termineA is null
                """)
        List<AppairageAppareilJpa> actifPourAppareil(@Param("numero") String numero);

        @Query("""
                select a from AppairageAppareilJpa a
                where a.numeroDeSerie = :numero and a.etablissement = :etablissement
                  and a.termineA is null
                """)
        List<AppairageAppareilJpa> actifDansLEtablissement(@Param("numero") String numero,
                                                           @Param("etablissement") String etablissement);

        List<AppairageAppareilJpa> findByUsagerIdAndEtablissementOrderByAppaireADesc(
                UUID usagerId, String etablissement);

        Page<AppairageAppareilJpa> findByEtablissementOrderByAppaireADesc(String etablissement,
                                                                          Pageable pageable);
    }

    public interface TrameObjetConnecteRepository extends JpaRepository<TrameRecueJpa, UUID> {

        Page<TrameRecueJpa> findByEtablissementOrderByRecueADesc(String etablissement,
                                                                 Pageable pageable);

        Page<TrameRecueJpa> findByEtablissementAndNumeroDeSerieOrderByRecueADesc(
                String etablissement, String numeroDeSerie, Pageable pageable);
    }

    // --- Appels audio et vidéo — section 10.6 de l'avis.

    public interface SessionAppelRepository extends JpaRepository<SessionAppelJpa, UUID> {

        Optional<SessionAppelJpa> findByIdentifiantAndEtablissement(UUID identifiant,
                                                                     String etablissement);

        @Query("""
                select a from SessionAppelJpa a
                where a.etablissement = :etablissement and a.usagerId = :usager
                  and a.etat in ('OUVERT', 'EN_COURS')
                order by a.ouvertA desc
                """)
        List<SessionAppelJpa> ouvertsDe(@Param("etablissement") String etablissement,
                                        @Param("usager") UUID usager);

        /**
         * Appels qui sonnent encore alors que le délai de réponse est passé.
         *
         * <p>Bornés en nombre : un balayage qui chargerait des milliers de lignes tiendrait la
         * base occupée pour un traitement qui doit passer inaperçu.
         */
        @Query("""
                select a from SessionAppelJpa a
                where a.etat = 'OUVERT' and a.ouvertA < :limite
                order by a.ouvertA
                """)
        List<SessionAppelJpa> ouvertsExpires(@Param("limite") java.time.Instant limite,
                                             org.springframework.data.domain.Limit lot);

        /**
         * Conversations en cours depuis plus longtemps qu'une conversation ne dure.
         *
         * <p>Filtrées sur le début de la conversation, non sur l'ouverture : c'est l'instant où
         * quelqu'un a décroché, et le seul dont l'ancienneté renseigne sur l'abandon.
         */
        @Query("""
                select a from SessionAppelJpa a
                where a.etat = 'EN_COURS' and a.demarreA is not null and a.demarreA < :limite
                order by a.demarreA
                """)
        List<SessionAppelJpa> enCoursAbandonnes(@Param("limite") java.time.Instant limite,
                                                org.springframework.data.domain.Limit lot);

        Page<SessionAppelJpa> findByEtablissementAndUsagerIdOrderByOuvertADesc(String etablissement,
                                                                               UUID usagerId,
                                                                               Pageable pageable);

        @Query("""
                select
                  sum(case when a.etat in ('OUVERT', 'EN_COURS') then 1 else 0 end),
                  sum(case when a.etat = 'TERMINE' then 1 else 0 end),
                  sum(case when a.etat = 'MANQUE' then 1 else 0 end)
                from SessionAppelJpa a
                where a.etablissement = :etablissement and a.ouvertA >= :depuis
                """)
        List<Object[]> compteurs(@Param("etablissement") String etablissement,
                                 @Param("depuis") Instant depuis);

        /**
         * Durées des appels aboutis. La somme est calculée hors base : additionner des écarts
         * d'horodatage en SQL portable oblige à des fonctions propres à chaque moteur, et H2 ne
         * les exprime pas comme PostgreSQL.
         */
        @Query("""
                select a.demarreA, a.termineA from SessionAppelJpa a
                where a.etablissement = :etablissement and a.ouvertA >= :depuis
                  and a.demarreA is not null and a.termineA is not null
                """)
        List<Object[]> dureesAbouties(@Param("etablissement") String etablissement,
                                      @Param("depuis") Instant depuis);
    }

    public interface ProfilUtilisateurRepository extends JpaRepository<ProfilUtilisateurJpa, String> {

        List<ProfilUtilisateurJpa> findByIdentifiantUtilisateurInAndEtablissement(
                List<String> identifiants, String etablissement);
    }

    public interface UsagerRepository extends JpaRepository<UsagerJpa, UUID> {

        Optional<UsagerJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

        Optional<UsagerJpa> findByNamAndEtablissement(String nam, String etablissement);

        List<UsagerJpa> findByEtablissementAndIdentifiantIn(String etablissement,
                                                            Collection<UUID> identifiants);

        /** Le nom ou le prénom sans égard aux accents (US-601), ou le NAM, contient le motif plié. */
        String CORRESPOND_AU_MOTIF = "(lower(function('translate', u.nom" + PliageDesAccents.FIN + " like :motif"
                + " or lower(function('translate', u.prenom" + PliageDesAccents.FIN + " like :motif"
                + " or lower(u.nam) like :motif)";

        /**
         * Recherche par nom, prénom ou numéro d'assurance maladie.
         *
         * <p>Les trois à la fois : une intervenante cherche par le nom, un agent d'inscription
         * par le numéro figurant sur la carte, et personne ne veut choisir un mode de recherche
         * avant de taper. Le nom et le prénom se comparent sans égard aux accents (US-601, {@link PliageDesAccents});
         * le motif est plié de même par l'appelant.
         */
        @Query("select u from UsagerJpa u where u.etablissement = :etablissement and " + CORRESPOND_AU_MOTIF
                + " order by u.nom, u.prenom")
        org.springframework.data.domain.Page<UsagerJpa> rechercher(
                @Param("etablissement") String etablissement,
                @Param("motif") String motif,
                Pageable pagination);

        /** La même recherche, hors de ces usagers — les dossiers archivés (ADR-0092). */
        @Query("select u from UsagerJpa u where u.etablissement = :etablissement and " + CORRESPOND_AU_MOTIF
                + " and u.identifiant not in :exclus order by u.nom, u.prenom")
        org.springframework.data.domain.Page<UsagerJpa> rechercherHors(
                @Param("etablissement") String etablissement,
                @Param("motif") String motif,
                @Param("exclus") Collection<UUID> exclus,
                Pageable pagination);

        /** La même recherche, parmi ces usagers seulement — le filtre « archivés » (ADR-0092). */
        @Query("select u from UsagerJpa u where u.etablissement = :etablissement and " + CORRESPOND_AU_MOTIF
                + " and u.identifiant in :retenus order by u.nom, u.prenom")
        org.springframework.data.domain.Page<UsagerJpa> rechercherParmi(
                @Param("etablissement") String etablissement,
                @Param("motif") String motif,
                @Param("retenus") Collection<UUID> retenus,
                Pageable pagination);
    }

    /** Registre des établissements : aucune requête n'y filtre par locataire — c'est le registre. */
    public interface EtablissementRepository extends JpaRepository<EtablissementJpa, String> {
        List<EtablissementJpa> findAllByOrderByNomAsc();
    }

    public interface ModeleParametrageRepository extends JpaRepository<ModeleParametrageJpa, String> {
        List<ModeleParametrageJpa> findAllByOrderByCodeAsc();
    }

    public interface RapportApplicationModeleRepository extends JpaRepository<RapportApplicationModeleJpa, UUID> {
        List<RapportApplicationModeleJpa> findByEtablissementOrderByAppliqueADesc(String etablissement);
    }

    public interface ContratEtablissementRepository extends JpaRepository<ContratEtablissementJpa, String> {
    }

    public interface ParametreEtablissementRepository
            extends JpaRepository<ParametreEtablissementJpa, ParametreEtablissementJpa.Cle> {
        List<ParametreEtablissementJpa> findByEtablissementAndModuleCle(String etablissement, String moduleCle);
    }

    public interface RoleEtablissementRepository extends JpaRepository<RoleEtablissementJpa, UUID> {
        List<RoleEtablissementJpa> findByEtablissement(String etablissement);

        /**
         * Les rôles de l'établissement, verrouillés en écriture jusqu'à la fin de la transaction :
         * deux requêtes qui alignent en même temps les rôles de départ sur leur modèle écriraient
         * sinon deux fois les mêmes permissions (clé primaire de role_permission).
         */
        @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
        @Query("select r from RoleEtablissementJpa r where r.etablissement = :etablissement")
        List<RoleEtablissementJpa> verrouillerParEtablissement(@Param("etablissement") String etablissement);
    }

    public interface AttributionRoleRepository
            extends JpaRepository<AttributionRoleJpa, AttributionRoleJpa.Cle> {
        List<AttributionRoleJpa> findByEtablissementAndCompte(String etablissement, String compte);

        List<AttributionRoleJpa> findByEtablissementAndRoleId(String etablissement, UUID roleId);
    }

    public interface ValeurReferentielRepository extends JpaRepository<ValeurReferentielJpa, UUID> {
        List<ValeurReferentielJpa> findByEtablissementAndTypeCle(String etablissement, String typeCle);
    }

    public interface ReglageDeModuleRepository
            extends JpaRepository<ReglageDeModuleJpa, ReglageDeModuleJpa.Cle> {
        List<ReglageDeModuleJpa> findByEtablissementAndModuleCle(String etablissement, String moduleCle);

        @org.springframework.data.jpa.repository.Modifying
        @org.springframework.data.jpa.repository.Query(
                "delete from ReglageDeModuleJpa r where r.etablissement = :etablissement and r.moduleCle = :module")
        void deleteByEtablissementAndModuleCle(
                @org.springframework.data.repository.query.Param("etablissement") String etablissement,
                @org.springframework.data.repository.query.Param("module") String module);
    }

    public interface ModuleDuTenantRepository
            extends JpaRepository<ModuleDuTenantJpa, ModuleDuTenantJpa.Cle> {
        List<ModuleDuTenantJpa> findByEtablissement(String etablissement);

        @org.springframework.data.jpa.repository.Modifying
        @org.springframework.data.jpa.repository.Query(
                "delete from ModuleDuTenantJpa m where m.etablissement = :etablissement")
        void deleteByEtablissement(
                @org.springframework.data.repository.query.Param("etablissement") String etablissement);
    }

    /** FONC-S13 — registre des autorisations d'IA : aucune suppression n'est offerte par l'adaptateur. */
    public interface AutorisationIaRepository extends JpaRepository<AutorisationIaJpa, UUID> {
        List<AutorisationIaJpa> findByEtablissement(String etablissement);
    }

    public interface DecisionAutorisationIaRepository
            extends JpaRepository<DecisionAutorisationIaJpa, DecisionAutorisationIaJpa.Cle> {
        List<DecisionAutorisationIaJpa> findByAutorisationIn(Collection<UUID> autorisations);
    }

    public interface ModuleCatalogueRepository extends JpaRepository<ModuleCatalogueJpa, String> {
        List<ModuleCatalogueJpa> findAllByOrderByCleAsc();
    }

    /**
     * Réglage des rappels — une ligne par établissement, dont le code est la clé.
     *
     * <p>Aucune méthode de recherche : on ne lit jamais le réglage d'un autre établissement, et
     * l'absence de requête transversale rend cette garantie lisible depuis l'interface elle-même.
     */
    public interface ReglageDesRappelsRepository
            extends JpaRepository<ReglageDesRappelsJpa, String> {
    }

    /** Provenance des questionnaires — clé composite (établissement, code). */
    public interface ProvenanceQuestionnaireRepository
            extends JpaRepository<ProvenanceQuestionnaireJpa, ProvenanceQuestionnaireJpa.Cle> {
        List<ProvenanceQuestionnaireJpa> findByCleEtablissementOrderByCleCodeAsc(
                String etablissement);
    }

    /** Les invitations au portail (US-642, ADR-0244). */
    public interface InvitationAuPortailDeLUsagerRepository extends JpaRepository<InvitationAuPortailDeLUsagerJpa, UUID> {

        Optional<InvitationAuPortailDeLUsagerJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

        List<InvitationAuPortailDeLUsagerJpa> findByEtablissementAndUsagerIdOrderByEmiseADescIdentifiantDesc(
                String etablissement, UUID usagerId);

        /** US-643 — verrouillée en écriture jusqu'à la fin de la transaction : une activation à la fois par lien. */
        @Lock(LockModeType.PESSIMISTIC_WRITE)
        @Query("select i from InvitationAuPortailDeLUsagerJpa i where i.empreinteDuJeton = :empreinte")
        Optional<InvitationAuPortailDeLUsagerJpa> verrouillerParEmpreinteDuJeton(@Param("empreinte") String empreinte);

        /** La plus récente des invitations consommées pour ce compte : une réémission (US-645) en ajoute une. */
        Optional<InvitationAuPortailDeLUsagerJpa> findFirstByCompteOuvertOrderByConsommeeADesc(String compteOuvert);
    }

    /** Les suspensions de comptes (US-647, ADR-0244). */
    public interface SuspensionDeCompteRepository extends JpaRepository<SuspensionDeCompteJpa, UUID> {

        List<SuspensionDeCompteJpa> findByEtablissementAndCauseOrderBySuspendueLeAscIdentifiantAsc(String etablissement,
                                                                                                   UUID cause);

        /** US-645 : les suspensions en vigueur d'un compte, la plus récente d'abord. */
        List<SuspensionDeCompteJpa> findByEtablissementAndCompteAndLeveeLeIsNullOrderBySuspendueLeDescIdentifiantAsc(
                String etablissement, String compte);
    }

    /** Les avis aux comptes (US-647, ADR-0244). */
    public interface AvisAuCompteRepository extends JpaRepository<AvisAuCompteJpa, UUID> {

        List<AvisAuCompteJpa> findByEtablissementAndCompteAndLuLeIsNullOrderByEmisLeAscIdentifiantAsc(
                String etablissement, String compte);

        Optional<AvisAuCompteJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);

        List<AvisAuCompteJpa> findByEtablissementAndCauseOrderByEmisLeAscIdentifiantAsc(String etablissement,
                                                                                         UUID cause);
    }

    /** Les reports de consentement à la fusion (US-647). */
    public interface ReportDeConsentementRepository extends JpaRepository<ReportDeConsentementJpa, UUID> {

        List<ReportDeConsentementJpa> findByEtablissementAndCauseOrderByReporteLeAscIdentifiantAsc(String etablissement,
                                                                                                   UUID cause);
    }

    /** Les groupes du fournisseur qui proposent des rôles (US-629, ADR-0249). */
    public interface CorrespondanceGroupeRoleRepository extends JpaRepository<CorrespondanceGroupeRoleJpa, UUID> {

        List<CorrespondanceGroupeRoleJpa> findByEtablissementAndRetireeLeIsNullOrderByDeclareeLeAscIdentifiantAsc(
                String etablissement);

        Optional<CorrespondanceGroupeRoleJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);
    }

    /** Les rôles proposés à la première connexion institutionnelle (US-629, ADR-0249). */
    public interface PropositionDeRoleRepository extends JpaRepository<PropositionDeRoleJpa, UUID> {

        List<PropositionDeRoleJpa> findByEtablissementAndDecisionIsNullOrderByProposeeLeAscIdentifiantAsc(
                String etablissement);

        Optional<PropositionDeRoleJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);
    }

    /** Les liaisons institutionnelles préparées par l'administration (ADR-0261). */
    public interface LiaisonPrepareeRepository extends JpaRepository<LiaisonPrepareeJpa, UUID> {

        List<LiaisonPrepareeJpa> findByEtablissementAndIssueIsNullOrderByPrepareeLeAscIdentifiantAsc(
                String etablissement);
    }

    /** Les représentations des usagers inaptes ou mineurs (US-646, ADR-0263). */
    public interface RepresentationDeLUsagerRepository extends JpaRepository<RepresentationDeLUsagerJpa, UUID> {

        List<RepresentationDeLUsagerJpa> findByEtablissementAndUsagerIdOrderByDesigneeLeDescIdentifiantDesc(
                String etablissement, UUID usagerId);

        Optional<RepresentationDeLUsagerJpa> findFirstByEtablissementAndInvitationIdAndCompteIsNullAndMotifDeFinIsNull(
                String etablissement, UUID invitationId);

        List<RepresentationDeLUsagerJpa> findByEtablissementAndMotifDeFinIsNullOrderByDesigneeLeAscIdentifiantAsc(
                String etablissement);
    }

    /** Les inaptitudes consignées aux fiches des usagers (US-646, ADR-0263). */
    public interface InaptitudeDeLUsagerRepository extends JpaRepository<InaptitudeDeLUsagerJpa, UUID> {

        List<InaptitudeDeLUsagerJpa> findByEtablissementAndUsagerIdOrderByConsigneeLeDescIdentifiantDesc(
                String etablissement, UUID usagerId);
    }
}
