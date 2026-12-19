package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.usager.ParametresAuLieu;
import ca.vinaitsolution.telesoin.application.identite.ChargementDesRoles;
import ca.vinaitsolution.telesoin.application.notification.EmettreDesNotifications;
import ca.vinaitsolution.telesoin.application.planification.FrequenceDeLaVeille;
import ca.vinaitsolution.telesoin.application.planification.VeillerSurLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.DepotAnomaliesRelevees;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.profil.DepotProfils;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.application.planification.EcritureNotifiee;
import ca.vinaitsolution.telesoin.application.planification.AssignerLesIntervenants;
import ca.vinaitsolution.telesoin.application.planification.ConsulterLAgenda;
import ca.vinaitsolution.telesoin.application.planification.ConsulterMesProchainesVisites;
import ca.vinaitsolution.telesoin.application.planification.GererLesCompetences;
import ca.vinaitsolution.telesoin.application.planification.InterventionsAuDossier;
import ca.vinaitsolution.telesoin.application.planification.LireUneOccurrence;
import ca.vinaitsolution.telesoin.application.planification.PermissionsConnuesDesComptes;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesInterventions;
import ca.vinaitsolution.telesoin.application.planification.AppliquerLePlanDeRoutes;
import ca.vinaitsolution.telesoin.application.planification.ConsulterMesAvisDAffectation;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import ca.vinaitsolution.telesoin.domain.route.DepotJustificationsDEcart;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesExecutees;
import ca.vinaitsolution.telesoin.application.servicerendu.ExecutionDesVisitesParLesServicesRendus;
import ca.vinaitsolution.telesoin.application.planification.SignalerLesAnomaliesDePlanification;
import ca.vinaitsolution.telesoin.application.planification.SuivreLaRouteExecutee;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesRoutes;
import ca.vinaitsolution.telesoin.application.planification.ReconstituerLesTraces;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesReconstituees;
import ca.vinaitsolution.telesoin.domain.route.TailleDeLot;
import ca.vinaitsolution.telesoin.application.organisation.ParametresDesLieux;
import ca.vinaitsolution.telesoin.application.planification.RegleDesConflitsDeLEtablissement;
import ca.vinaitsolution.telesoin.application.planification.ReglesDeTravailDesLieux;
import ca.vinaitsolution.telesoin.application.planification.RemplacerUnIntervenant;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaContinuite;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaPlanification;
import ca.vinaitsolution.telesoin.application.planification.SuspendreLesServices;
import ca.vinaitsolution.telesoin.application.planification.ProposerLaContinuite;
import ca.vinaitsolution.telesoin.application.planification.TransfererLaCharge;
import ca.vinaitsolution.telesoin.application.plateforme.GardeDesModules;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.continuite.ChargeDUnAutreModule;
import ca.vinaitsolution.telesoin.domain.continuite.DepotContinuite;
import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import ca.vinaitsolution.telesoin.domain.horaire.DepotAbsences;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibilitesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.identite.DepotAttributionsDeRoles;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.DepotPortsDAttache;
import ca.vinaitsolution.telesoin.domain.planification.DepotCompetencesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.planification.DepotInterventionsPlanifiees;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.domain.route.DepotAvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.usager.ConsignesEnVigueur;
import ca.vinaitsolution.telesoin.domain.usager.ConsignesExigeantDeuxIntervenants;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.MilieuxDeVieEnVigueur;
import ca.vinaitsolution.telesoin.application.planification.ReglagesDuReleve;
import ca.vinaitsolution.telesoin.application.planification.ReleverLesHoraires;
import ca.vinaitsolution.telesoin.domain.planification.HorairesPlanifies;
import ca.vinaitsolution.telesoin.domain.planification.TachesAssociees;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Planification des interventions, contrôles à l'assignation et agenda unifié (critères 5.2, 5.3 et 5.8
 * du Devis, ADR-0040). Le calendrier est celui de l'établissement — instant, jour civil et fuseau —, les
 * identifiants aléatoires : les essais les remplacent. La disponibilité vient du port des horaires (E1),
 * la gravité des conflits des paramètres du module.
 *
 * <p>Les regroupements de dépendances sont des valeurs construites ici, non des beans : les objets de la
 * couche application que Spring gère sont enveloppés par les aspects (journal, garde des modules), ce
 * qu'un enregistrement ne permet pas.
 */
@Configuration
public class ConfigurationPlanification {

    private final SourcesDeLaPlanification sources;
    private final SourcesDeLaContinuite continuite;

    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public ConfigurationPlanification(DepotInterventionsPlanifiees interventions,
                                      DepotCompetencesDesIntervenants competences, DepotOrganisation organisation,
                                      ConsulterLesReferentiels referentiels, ParametresDEtablissement parametres,
                                      DisponibilitesDesIntervenants disponibilites, ChargementDesRoles roles,
                                      DepotAttributionsDeRoles attributions, DepotComptes comptes,
                                      DepotUsagers usagers, PorteeDAccesAuDossier portee,
                                      RattachementsDeLUsager rattachements, ConsignesEnVigueur consignes,
                                      ConsignesExigeantDeuxIntervenants exigences, MilieuxDeVieEnVigueur milieux,
                                      DepotContinuite depotContinuite,
                                      List<ChargeDUnAutreModule> autresCharges, TransactionUnique transaction,
                                      ParametresDesLieux lieux, ParametresAuLieu parametresAuLieu) {
        this.sources = new SourcesDeLaPlanification(interventions, competences, organisation, referentiels, parametres,
                UUID::randomUUID, new SourcesDeLaPlanification.Controles(disponibilites,
                new PermissionsConnuesDesComptes(roles, attributions, comptes),
                RegleDesConflitsDeLEtablissement.desLieux(parametresAuLieu), exigences,
                new ReglesDeTravailDesLieux(lieux, organisation)),
                new SourcesDeLaPlanification.Dossiers(usagers, portee, rattachements, consignes, milieux));
        this.continuite = new SourcesDeLaContinuite(depotContinuite, autresCharges, transaction);
    }

    /** Planifier les routes d'une équipe (critères 6.1, 6.2, 6.5, 6.6, 6.7; ADR-0062). */
    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public PlanifierLesRoutes planifierLesRoutes(@Value("${telesoin.routes.geocodeur:}") String geocodeur,
                                                 @Value("${telesoin.routes.itineraires:}") String itineraires,
                                                 @Value("${telesoin.routes.optimiseur:}") String optimiseur,
                                                 @Value("${telesoin.routes.autorite:}") String autorite,
                                                 DepotLieux lieux, DepotRoutes routes, DepotPortsDAttache portsDAttache,
                                                 TransactionUnique transaction, EmettreDesNotifications notifications,
                                                 DepotProfils profils, DepotComptes comptes,
                                                 ParametresDEtablissement parametres,
                                                 ConsulterLesReferentiels referentiels) {
        return new PlanifierLesRoutes(sources, ConfigurationDesRoutes.moteurs(
                new ConfigurationDesRoutes.Adresses(geocodeur, itineraires, optimiseur), autorite),
                new PlanifierLesRoutes.Registres(lieux, routes, portsDAttache, new PlanifierLesRoutes.Composition(
                        AdaptateursDeLaCompositionDesRoutes.categories(profils, comptes),
                        AdaptateursDeLaCompositionDesRoutes.regles(parametres, referentiels))),
                new EcritureNotifiee(transaction, notifications));
    }

    /**
     * Reprendre les tracés manquants des plans antérieurs au tracé (critère 6.3, ADR-0144) : le même moteur
     * d'itinéraires que la planification, par lots bornés; sans moteur configuré, la reprise ne fait rien et le dit.
     */
    @Bean
    @SuppressWarnings("java:S107") // Configuration déclarative : chaque dépendance arrive par injection.
    public ReconstituerLesTraces reconstituerLesTraces(@Value("${telesoin.routes.itineraires:}") String itineraires,
                                                       @Value("${telesoin.routes.autorite:}") String autorite,
                                                       @Value("${telesoin.routes.reprise-des-traces.lot:100}") int lot,
                                                       DepotTracesReconstituees traces, DepotLieux lieux,
                                                       DepotPortsDAttache portsDAttache,
                                                       DepotEtablissements etablissements) {
        return new ReconstituerLesTraces(sources, new ReconstituerLesTraces.Registres(traces, lieux, portsDAttache,
                etablissements), ConfigurationDesRoutes.serviceDesTraces(itineraires, autorite), new TailleDeLot(lot));
    }

    /** Appliquer le plan de routes aux assignations et aviser les intervenants touchés (critère 6.5, ADR-0069). */
    @Bean
    public AppliquerLePlanDeRoutes appliquerLePlanDeRoutes(DepotRoutes routes, DepotAvisDAffectation avis,
                                                           TransactionUnique transaction,
                                                           EmettreDesNotifications notifications) {
        return new AppliquerLePlanDeRoutes(sources, routes, avis, new EcritureNotifiee(transaction, notifications));
    }

    /** Les anomalies de planification signalées aux responsables d'une équipe (critère 6.7, ADR-0072). */
    @Bean
    public SignalerLesAnomaliesDePlanification signalerLesAnomaliesDePlanification(DepotRoutes routes) {
        return new SignalerLesAnomaliesDePlanification(sources, routes);
    }

    /**
     * La veille périodique de l'agenda (critère 6.7, ADR-0109) : dans les établissements où la planification est
     * offerte, jusqu'à l'horizon que chacun fixe.
     */
    @Bean
    public VeillerSurLaPlanification veillerSurLaPlanification(DepotRoutes routes,
                                                               DepotAnomaliesRelevees relevees,
                                                               DepotEtablissements etablissements,
                                                               GardeDesModules garde,
                                                               ParametresDEtablissement parametres,
                                                               EmettreDesNotifications notifications) {
        return new VeillerSurLaPlanification(sources, new VeillerSurLaPlanification.Suivi(routes, relevees),
                new VeillerSurLaPlanification.Perimetre(etablissements, planificationOfferte(garde), VeillerSurLaPlanification.horizonSelon(parametres),
                FrequenceDeLaVeille.selon(parametres)), notifications);
    }

    /** La planification est offerte là où son module est actif. */
    static VeillerSurLaPlanification.PlanificationOfferte planificationOfferte(GardeDesModules garde) {
        CleDeModule module = new CleDeModule(RegleDesConflitsDeLEtablissement.MODULE);
        return systeme -> garde.estActif(systeme, module);
    }

    /** La route exécutée comparée au plan, et les motifs des écarts (critère 6.6, ADR-0070). */
    @Bean
    public SuivreLaRouteExecutee suivreLaRouteExecutee(DepotRoutes routes, DepotServicesRendus services,
                                                       DepotJustificationsDEcart justifications,
                                                       ParametresDEtablissement parametres,
                                                       DepotTracesExecutees traces,
                                                       ParametresAuLieu parametresAuLieu) {
        // Le tracé de la route exécutée (ADR-0207) : réglage du module « terrain », qui le recueille.
        return new SuivreLaRouteExecutee(sources, routes, new ExecutionDesVisitesParLesServicesRendus(services),
                justifications, SuivreLaRouteExecutee.toleranceDesLieux(parametresAuLieu),
                new SuivreLaRouteExecutee.TracesDesRoutes(traces,
                        ca.vinaitsolution.telesoin.application.tournee.ReglesDeLaTourneeDeLEtablissement
                                .traceSelon(parametres)));
    }

    /** Les avis d'affectation de l'intervenant connecté (critère 6.5, ADR-0069). */
    @Bean
    public ConsulterMesAvisDAffectation consulterMesAvisDAffectation(DepotAvisDAffectation avis) {
        return new ConsulterMesAvisDAffectation(sources, avis);
    }

    /**
     * Remplacer un intervenant sur une intervention planifiée (critères 2.7, 5.5 et 6.5, ADR-0044) : les remplaçants
     * se classent aussi par territoire et temps de trajet (US-598), par les moteurs de routes de la planification.
     */
    @Bean
    public RemplacerUnIntervenant remplacerUnIntervenant(@Value("${telesoin.routes.geocodeur:}") String geocodeur,
                                                         @Value("${telesoin.routes.itineraires:}") String itineraires,
                                                         @Value("${telesoin.routes.autorite:}") String autorite,
                                                         DepotLieux lieux, DepotPortsDAttache portsDAttache) {
        java.net.http.HttpClient client = ConfigurationDesRoutes.client(autorite);
        return new RemplacerUnIntervenant(sources, new RemplacerUnIntervenant.MoteursDeProximite(
                ConfigurationDesRoutes.geocodeur(geocodeur, client), ConfigurationDesRoutes.itineraires(itineraires, client),
                lieux, portsDAttache));
    }

    /** Suspendre et reprendre les services d'un usager (critère 5.11, ADR-0044). */
    @Bean
    public SuspendreLesServices suspendreLesServices() {
        return new SuspendreLesServices(sources, continuite);
    }

    /**
     * Transférer le suivi d'un usager ou toute la charge d'un intervenant (critères 2.7 et 5.12, ADR-0044) :
     * chaque autre module offre l'adaptateur de sa charge, que le transfert appelle sans le connaître.
     */
    @Bean
    public TransfererLaCharge transfererLaCharge() {
        return new TransfererLaCharge(sources, continuite);
    }

    /**
     * Proposer, pour chaque absence, la voie de continuité que fixe le seuil de son type (US-584, ADR-0186) : les
     * absences viennent du port des horaires, comme la disponibilité.
     */
    @Bean
    public ProposerLaContinuite proposerLaContinuite(DepotAbsences absences) {
        return new ProposerLaContinuite(sources, absences);
    }

    @Bean
    public PlanifierLesInterventions planifierLesInterventions() {
        return new PlanifierLesInterventions(sources);
    }

    @Bean
    public AssignerLesIntervenants assignerLesIntervenants() {
        return new AssignerLesIntervenants(sources);
    }

    @Bean
    public ConsulterLAgenda consulterLAgenda() {
        return new ConsulterLAgenda(sources);
    }

    /** Une occurrence lue par son identifiant : l'agenda s'ouvre sur elle depuis son adresse (US-575, Q-E01-2). */
    @Bean
    public LireUneOccurrence lireUneOccurrence() {
        return new LireUneOccurrence(sources);
    }

    /** Les prochaines visites de la personne suivie, pour elle ou son proche consenti (US-594, M11; E-M1). */
    @Bean
    public ConsulterMesProchainesVisites consulterMesProchainesVisites(DepotProfils profils) {
        return new ConsulterMesProchainesVisites(sources, profils);
    }

    /**
     * Le relevé quotidien des horaires par un système de l'organisme (critère 17.6, addenda no 3; ADR-0231) : la
     * fenêtre et la page par défaut sont des réglages de la plateforme ({@code telesoin.releve.*}).
     */
    @Bean
    public ReleverLesHoraires releverLesHoraires(HorairesPlanifies horaires, TachesAssociees taches,
                                                 DepotFichesUsager fiches,
                                                 @Value("${telesoin.releve.jours-avant:1}") int joursAvant,
                                                 @Value("${telesoin.releve.jours-apres:14}") int joursApres,
                                                 @Value("${telesoin.releve.taille:1000}") int taille) {
        return new ReleverLesHoraires(sources, new ReleverLesHoraires.SourcesDuReleve(horaires, taches, fiches,
                new ReglagesDuReleve(joursAvant, joursApres, taille)));
    }

    /** Les interventions planifiées de l'usager dans la chronologie et l'historique de son dossier (ADR-0042). */
    @Bean
    public InterventionsAuDossier interventionsAuDossier() {
        return new InterventionsAuDossier(sources);
    }

    @Bean
    public GererLesCompetences gererLesCompetences(ParametresDEtablissement parametres) {
        return new GererLesCompetences(sources, GererLesCompetences.horizonSelon(parametres));
    }
}
