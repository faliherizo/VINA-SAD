package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.application.chronologie.ConsulterLeDossierChronologique;
import ca.vinaitsolution.telesoin.application.chronologie.ExporterLeDossier;
import ca.vinaitsolution.telesoin.application.consentement.ConsentementsAuDossier;
import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.demande.DemandesAuDossier;
import ca.vinaitsolution.telesoin.application.demande.GererLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.SourcesDesDemandes;
import ca.vinaitsolution.telesoin.application.dossier.VoletsDuTelesuivi;
import ca.vinaitsolution.telesoin.application.intervention.NotesAuDossier;
import ca.vinaitsolution.telesoin.application.plan.PlansAuDossier;
import ca.vinaitsolution.telesoin.application.planification.InterventionsAuDossier;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaPlanification;
import ca.vinaitsolution.telesoin.application.questionnaire.FichesAuDossier;
import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie;
import ca.vinaitsolution.telesoin.application.sante.SanteAuDossier;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.application.usager.FicheAuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ProducteurDuPaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.consentement.FinaliteDeConsentement;
import ca.vinaitsolution.telesoin.domain.demande.CycleDeVieDesDemandes;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plan.ElementDuPlan;
import ca.vinaitsolution.telesoin.domain.plan.EtatDeLElement;
import ca.vinaitsolution.telesoin.domain.plan.PlanDIntervention;
import ca.vinaitsolution.telesoin.domain.plan.TypeDePlan;
import ca.vinaitsolution.telesoin.domain.planification.Caracteristiques;
import ca.vinaitsolution.telesoin.domain.planification.FenetreHoraire;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.sante.ProblemeDeSante;
import ca.vinaitsolution.telesoin.domain.usager.ChangementDeChamp;
import ca.vinaitsolution.telesoin.domain.usager.ModificationDeLaFiche;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

/**
 * Banc d'essai de la chronologie et de l'historique du dossier (US-417, ADR-0042) : l'usagère du banc de
 * consignation (notes, fiches de formulaire et leurs corrections), et, branchées sur des registres en
 * mémoire, chacune des autres rubriques — plans, demandes, interventions planifiées, consentements, fiche
 * de l'usager, dossier de santé. Partagé par les essais unitaires et les scénarios BDD.
 */
public final class DossierChronologiqueDEssai {

    public static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    public static final IdentifiantEquipe NORD = new IdentifiantEquipe(new UUID(7, 1));
    public static final IdentifiantEquipe SUD = new IdentifiantEquipe(new UUID(7, 2));
    private static final List<String> RECEPTION = List.of("demandes.demandes.consulter",
            "demandes.demandes.recevoir", "demandes.listes-d-attente.consulter");

    public final ConsignationDEssai banc = new ConsignationDEssai();
    public final IdentifiantUsager rita = banc.rita.identifiant();
    public final Clock horloge = Clock.fixed(ConsignationDEssai.MAINTENANT, TORONTO);
    public final DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
    public final PlansDInterventionEnMemoire plans = new PlansDInterventionEnMemoire();
    public final DemandesEnMemoire.Demandes demandes = new DemandesEnMemoire.Demandes();
    public final PlanificationEnMemoire.Interventions interventions = new PlanificationEnMemoire.Interventions();
    public final DeclarationsDeConsentementEnMemoire declarations = new DeclarationsDeConsentementEnMemoire();
    public final FicheUsagerEnMemoire.Historique historiqueDeLaFiche = new FicheUsagerEnMemoire.Historique();
    public final DepotsEnMemoire.Problemes problemes = new DepotsEnMemoire.Problemes();
    public final DepotsEnMemoire.Consultations consultations = new DepotsEnMemoire.Consultations();
    public final DepotsEnMemoire.Mesures mesures = new DepotsEnMemoire.Mesures();
    public final DepotsEnMemoire.Alertes alertes = new DepotsEnMemoire.Alertes();
    public final DepotsEnMemoire.Syntheses syntheses = new DepotsEnMemoire.Syntheses();
    public final Set<CleDeModule> modulesInactifs = new HashSet<>();
    public final PorteeDuDossier portee = PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), horloge);
    public final ConsulterLeDossierChronologique.Sources sources;
    public final ConsulterLeDossierChronologique.Acces acces;
    public final ConsulterLeDossierChronologique dossier;
    private final GererLesDemandes gererLesDemandes;
    private final AtomicLong compteur = new AtomicLong();

    public final ContexteAutorisation infirmiere = banc.infirmiere;
    public final ContexteAutorisation pilote = new ContexteAutorisation("pilote.essai", ConsignationDEssai.ICI,
            Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));

    public DossierChronologiqueDEssai() {
        organisation.enregistrerEquipe(Equipe.constituer(NORD, ConsignationDEssai.ICI, "CLSC-NORD",
                "Soutien à domicile Nord", Set.of("inf.essai", "pilote.essai")));
        organisation.enregistrerEquipe(Equipe.constituer(SUD, ConsignationDEssai.ICI, "CLSC-SUD",
                "Soutien à domicile Sud", Set.of("inf.sud")));
        CyclesDeVie cycles = new CyclesDeVie(List.of(CycleDeVieDesDemandes.DECLARATION), new CyclesDeVieDEssai(),
                CatalogueDesModules.constituer(List.of(DescripteurDeModule.declarer("demandes", "1", Set.of(),
                        Set.of("demande"), false).avecPermissions("demandes.traiter"))), horloge);
        SourcesDesDemandes sourcesDesDemandes = new SourcesDesDemandes(demandes, banc.usagers, organisation,
                banc.referentiels.consultation(), cycles, etablissement -> horloge, this::identifiant);
        gererLesDemandes = new GererLesDemandes(sourcesDesDemandes, new SocleOrganisationnelEnMemoire.Rattachements());
        SourcesDeLaPlanification sourcesDeLaPlanification = new SourcesDeLaPlanification(interventions,
                new PlanificationEnMemoire.Competences(), organisation, banc.referentiels.consultation(),
                // La chronologie ne contrôle aucune assignation : pas de disponibilités à lire.
                etablissement -> horloge, this::identifiant, new SourcesDeLaPlanification.Controles(null,
                (contexte, intervenant, permission) -> true, etablissement -> RegleDesConflits.parDefaut(),
                (contexte, lesUsagers) -> java.util.Map.of()),
                new SourcesDeLaPlanification.Dossiers(banc.usagers, portee, aucunRattachement(),
                        (contexte, lesUsagers) -> java.util.Map.of(), (contexte, vise, jour) -> java.util.Optional.empty()));
        sources = new ConsulterLeDossierChronologique.Sources(
                List.of(new NotesAuDossier(banc.interventions, banc.referentiels.consultation(), portee,
                                etablissement -> Duration.ofHours(24)),
                        new FichesAuDossier(banc.formulaires, banc.corrections),
                        new PlansAuDossier(plans, portee, etablissement -> horloge),
                        new DemandesAuDossier(sourcesDesDemandes),
                        new InterventionsAuDossier(sourcesDeLaPlanification),
                        new ConsentementsAuDossier(declarations, banc.referentiels.consultation()),
                        new SanteAuDossier(new ConsulterLaChronologie.Depots(problemes, new DepotsEnMemoire.Allergies(),
                                new DepotsEnMemoire.Medication(), consultations, new VoletsDuTelesuivi(mesures, alertes, syntheses)),
                                portee,
                                banc.referentiels.consultation())),
                List.of(new NotesAuDossier(banc.interventions, banc.referentiels.consultation(), portee,
                                etablissement -> Duration.ofHours(24)),
                        new FichesAuDossier(banc.formulaires, banc.corrections),
                        new PlansAuDossier(plans, portee, etablissement -> horloge),
                        new DemandesAuDossier(sourcesDesDemandes),
                        new InterventionsAuDossier(sourcesDeLaPlanification),
                        new ConsentementsAuDossier(declarations, banc.referentiels.consultation()),
                        new FicheAuDossier(historiqueDeLaFiche)));
        acces = new ConsulterLeDossierChronologique.Acces(banc.usagers, portee, etablissement -> horloge,
                contexte -> module -> !modulesInactifs.contains(module));
        dossier = new ConsulterLeDossierChronologique(sources, acces);
    }

    /** Les pièces jointes du dossier, déposées par le vrai cas d'utilisation sur des doubles en mémoire (ADR-0130). */
    public final PiecesJointesEnMemoire depotDesPieces = new PiecesJointesEnMemoire();
    public final EntrepotDeDocumentsEnMemoire entrepot = new EntrepotDeDocumentsEnMemoire();
    private final ServiceDeClesEnMemoire cles = new ServiceDeClesEnMemoire();
    public final ca.vinaitsolution.telesoin.application.cles.ChiffrerAuRepos chiffrement =
            new ca.vinaitsolution.telesoin.application.cles.ChiffrerAuRepos(cles,
                    new ca.vinaitsolution.telesoin.application.cles.GererLesCles(cles, new RegistreDesClesEnMemoire(),
                            horloge, UUID::randomUUID), new java.security.SecureRandom());

    /** Joindre au dossier, antivirus simulé, sur le registre et la portée de ce banc. */
    public ca.vinaitsolution.telesoin.application.piecejointe.JoindreAuDossier joindre() {
        return new ca.vinaitsolution.telesoin.application.piecejointe.JoindreAuDossier(
                new ca.vinaitsolution.telesoin.application.piecejointe.JoindreAuDossier.Stockage(depotDesPieces,
                        entrepot, chiffrement, new ca.vinaitsolution.telesoin.application.antivirus.ControleAntivirus(
                        new AnalyseurDeFichiersSimule(), ca.vinaitsolution.telesoin.domain.antivirus
                        .RegleDesFichiersNonAnalyses.ACCEPTER_EN_LE_SIGNALANT)),
                new ca.vinaitsolution.telesoin.application.piecejointe.JoindreAuDossier.Dossiers(banc.usagers, portee,
                        banc.referentiels.consultation()), horloge, UUID::randomUUID);
    }

    /** La vraie source des pièces jointes de l'export, sur les mêmes doubles. */
    public ca.vinaitsolution.telesoin.application.piecejointe.PiecesJointesAuDossier sourceDesPieces() {
        return new ca.vinaitsolution.telesoin.application.piecejointe.PiecesJointesAuDossier(depotDesPieces,
                new ca.vinaitsolution.telesoin.application.piecejointe.PiecesJointesAuDossier.Contenus(entrepot,
                        chiffrement), portee, banc.referentiels.consultation());
    }

    /** Les sources des pièces jointes que l'export lira (ADR-0130); aucune par défaut : les pièces sont non tenues. */
    public final List<ca.vinaitsolution.telesoin.domain.chronologie.SourceDesPiecesJointes> piecesJointes =
            new java.util.ArrayList<>();

    /**
     * L'export du dossier (lot B4, ADR-0054) sur les mêmes sources, mis en forme par cette fonction quel que soit
     * le format choisi (ADR-0088).
     */
    public ExporterLeDossier exporter(Function<DossierExporte, PaquetDuDossier> miseEnForme) {
        return exporter(Arrays.stream(FormatDuDossierExporte.values())
                .<ProducteurDuPaquetDuDossier>map(format -> new ProducteurDEssai(format, miseEnForme)).toList());
    }

    /** L'export du dossier sur les mêmes sources, avec ces producteurs. */
    public ExporterLeDossier exporter(List<ProducteurDuPaquetDuDossier> producteurs) {
        return new ExporterLeDossier(sources, acces, piecesJointes, producteurs);
    }

    /** Un producteur d'essai : il déclare son format et confie la mise en forme à la fonction donnée. */
    public record ProducteurDEssai(FormatDuDossierExporte format, Function<DossierExporte, PaquetDuDossier> miseEnForme)
            implements ProducteurDuPaquetDuDossier {

        @Override
        public PaquetDuDossier produire(DossierExporte dossier) {
            return miseEnForme.apply(dossier);
        }
    }

    private UUID identifiant() {
        return new UUID(0xC4, compteur.incrementAndGet());
    }

    private static RattachementsDeLUsager aucunRattachement() {
        return new RattachementsDeLUsager() {
            @Override
            public boolean demandeDe(ContexteAutorisation contexte, UUID demande, IdentifiantUsager usager) {
                return false;
            }

            @Override
            public boolean planDe(ContexteAutorisation contexte, UUID plan, IdentifiantUsager usager) {
                return false;
            }
        };
    }

    public UUID valeur(String type, String code) {
        return banc.referentiels.valeur(ConsignationDEssai.ICI, type, code);
    }

    /** Une demande de services reçue par l'inscription pour cette équipe, la veille. */
    public String demande(IdentifiantEquipe equipe, String objet) {
        ContexteAutorisation inscription = new ContexteAutorisation("agent.inscription", ConsignationDEssai.ICI,
                Set.of(), Set.of(), Set.copyOf(RECEPTION));
        return gererLesDemandes.recevoir(inscription, new GererLesDemandes.CommandeReception(rita.valeur(),
                valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"), null, null,
                valeur(ReferentielsDesDemandes.PROVENANCE, "CENTRE_HOSPITALIER"),
                valeur(ReferentielsDesDemandes.PRIORITE, "REGULIERE"), null, objet, null, equipe.valeur(),
                ConsignationDEssai.MAINTENANT.minus(Duration.ofDays(1)))).identifiant();
    }

    /** La demande assignée à l'infirmière, puis suspendue avec un motif, par le pilotage. */
    public void traiter(String demande) {
        // Une transition se décide sur les permissions résolues, comme en production.
        ContexteAutorisation traitement = new ContexteAutorisation("pilote.essai", ConsignationDEssai.ICI, Set.of(),
                Set.of(), Set.of("demandes.demandes.consulter", CycleDeVieDesDemandes.PERMISSION));
        gererLesDemandes.assigner(traitement, demande, "inf.essai", null);
        gererLesDemandes.transiter(traitement, demande, "SUSPENDRE", "Usagère hospitalisée");
    }

    /** Un plan de soins ouvert à son premier jour, révisé ensuite si un motif est donné. */
    public PlanDIntervention plan(LocalDate enVigueurLe, String motifDeRevision) {
        TypeDePlan type = TypeDePlan.depuis(banc.referentiels.lue(ConsignationDEssai.ICI, TypeDePlan.REFERENTIEL,
                "PLAN_DE_SOINS"));
        UUID cle = identifiant();
        PlanDIntervention plan = PlanDIntervention.ouvrir(new PlanDIntervention.EnteteDuPlan(identifiant(),
                        ConsignationDEssai.ICI, rita, new PlanDIntervention.Designation(type.id(), "Maintien à domicile",
                        Optional.empty())), type,
                new PlanDIntervention.Contenu(enVigueurLe, null, List.of(element(cle, "Prévenir les chutes"))),
                new PlanDIntervention.Auteur("inf.essai", ConsignationDEssai.MAINTENANT.minus(Duration.ofDays(5))));
        plans.ouvrir(plan);
        if (motifDeRevision != null) {
            plans.ajouterVersion(plan, plan.reviser(type, 1, new PlanDIntervention.Contenu(enVigueurLe.plusDays(1),
                            motifDeRevision, List.of(element(cle, "Prévenir les chutes"),
                            element(identifiant(), "Soutenir la proche aidante"))),
                    new PlanDIntervention.Auteur("inf.essai", ConsignationDEssai.MAINTENANT.minus(Duration.ofDays(4)))));
        }
        return plan;
    }

    private static ElementDuPlan element(UUID cle, String objectif) {
        return new ElementDuPlan(cle, new ElementDuPlan.Intention("Risque de chute", Optional.empty(), objectif,
                "Visites hebdomadaires"), List.of(), new ElementDuPlan.Suivi(Optional.empty(), null,
                EtatDeLElement.ACTIF, Optional.empty()));
    }

    /** Une visite planifiée pour l'équipe Nord, ce jour à 9 h, avec ses participants; annulée si un motif est donné. */
    public OccurrenceDIntervention visite(LocalDate jour, String motifDAnnulation) {
        InterventionPlanifiee intervention = new InterventionPlanifiee(identifiant(), ConsignationDEssai.ICI, NORD,
                Optional.of(rita), new Caracteristiques(
                new IdentifiantValeur(valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS")),
                new IdentifiantValeur(valeur(ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE")),
                new IdentifiantValeur(valeur(ReferentielsDeLaPlanification.PRIORITE, "REGULIERE")), "Domicile",
                Duration.ofMinutes(45), new FenetreHoraire(LocalTime.of(9, 0), LocalTime.of(10, 0)), Set.of()), jour,
                Optional.empty(), InterventionPlanifiee.Rattachement.AUCUN, "pilote.essai",
                ConsignationDEssai.MAINTENANT.minus(Duration.ofDays(6)));
        List<OccurrenceDIntervention> occurrences = intervention.occurrences(TORONTO, this::identifiant);
        interventions.planifier(intervention, occurrences);
        OccurrenceDIntervention occurrence = occurrences.getFirst();
        if (motifDAnnulation != null) {
            occurrence = occurrence.annuler(new Annulation("pilote.essai", ConsignationDEssai.MAINTENANT
                    .minus(Duration.ofDays(2)), motifDAnnulation));
            interventions.enregistrer(occurrence);
        }
        return occurrence;
    }

    /** Une déclaration de consentement à la finalité « Communications », recueillie verbalement. */
    public void consentement(DeclarationDeConsentement.Nature nature, int rang, Instant le) {
        declarations.ajouter(new DeclarationDeConsentement(identifiant(), ConsignationDEssai.ICI, rita,
                new IdentifiantValeur(valeur(FinaliteDeConsentement.REFERENTIEL, "COMMUNICATIONS")), rang, nature,
                new DeclarationDeConsentement.Preuve(le, "inf.essai",
                        new IdentifiantValeur(valeur(FinaliteDeConsentement.REFERENTIEL_DU_MOYEN, "VERBAL_EN_PERSONNE")),
                        nature == DeclarationDeConsentement.Nature.REVOCATION ? null : "2026-01", null)));
    }

    /** Une modification de la fiche : le téléphone changé par l'inscription. */
    public void ficheModifiee(Instant le) {
        historiqueDeLaFiche.ajouter(new ModificationDeLaFiche(rita, ConsignationDEssai.ICI, "agent.inscription", le,
                List.of(new ChangementDeChamp(ChangementDeChamp.TELEPHONE, "418 555-0101", "418 555-0199"),
                        new ChangementDeChamp(ChangementDeChamp.COURRIEL, null, "rita@exemple.ca"))));
    }

    /** Un problème de santé constaté ce jour-là. */
    public void probleme(String libelle, Instant constateA) {
        problemes.enregistrer(ProblemeDeSante.consigner(new ProblemeDeSante.Description(rita, ConsignationDEssai.ICI,
                libelle, null, constateA, null), "inf.essai", constateA));
    }
}
