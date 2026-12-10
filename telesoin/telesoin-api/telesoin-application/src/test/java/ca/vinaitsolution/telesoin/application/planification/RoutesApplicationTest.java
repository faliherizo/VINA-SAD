package ca.vinaitsolution.telesoin.application.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.AnomaliesReleveesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.HorairesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlanificationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.RoutesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.horaire.CalculerLesDisponibilites;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires.CommandeHoraire;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires.CommandeQuart;
import ca.vinaitsolution.telesoin.application.horaire.SourcesDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.PlanifierLesInterventions.CommandeIntervention;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeDAccesAuDossier;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.planification.Retrait;
import ca.vinaitsolution.telesoin.domain.route.DepotAvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.AvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.PositionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.ReglesDeLaTraceExecutee;
import ca.vinaitsolution.telesoin.domain.route.ProblemeDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import ca.vinaitsolution.telesoin.domain.usager.ConsigneSignalee;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import org.junit.jupiter.api.Nested;
import ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire;
import ca.vinaitsolution.telesoin.domain.notification.Canal;
import ca.vinaitsolution.telesoin.domain.notification.SujetDeNotification;
import ca.vinaitsolution.telesoin.domain.route.Polyligne;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Planifier les routes d'une équipe (critères 6.1, 6.2, 6.5, 6.6, 6.7; ADR-0062), sur doubles : un géocodeur qui
 * sert une table d'adresses, une matrice proportionnelle à la distance, un optimiseur glouton qui respecte
 * compétences, verrous et fenêtres. L'optimiseur réel (VROOM) est éprouvé sur son bac à sable.
 */
@DisplayName("Planifier les routes d'une équipe (critères 6.1, 6.2, 6.5, 6.6, 6.7)")
class RoutesApplicationTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate MARDI = LocalDate.of(2026, 11, 24);
    private static final String CLSC = "165, rue des Gouverneurs, Rimouski";
    private static final Map<String, Coordonnees> ADRESSES = Map.of(
            new AdresseNormalisee(CLSC).valeur(), new Coordonnees(48.4489, -68.5230),
            new AdresseNormalisee("12, rue des Érables").valeur(), new Coordonnees(48.4300, -68.5400),
            new AdresseNormalisee("150, avenue Rouleau").valeur(), new Coordonnees(48.4430, -68.5150));

    private final ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(),
            EnumSet.of(Role.ROLE_TS_PILOTAGE));
    private final List<String> geocodees = new ArrayList<>();
    private final RoutesEnMemoire.Plans routes = new RoutesEnMemoire.Plans();
    private final RoutesEnMemoire.Lieux lieux = new RoutesEnMemoire.Lieux();
    private final RoutesEnMemoire.Itineraires itineraires = new RoutesEnMemoire.Itineraires();
    private ReferentielsDEssai referentiels;
    private PlanifierLesInterventions planifier;
    private PlanifierLesRoutes router;
    private SourcesDeLaPlanification sources;
    private final RoutesEnMemoire.Avis avisEmis = new RoutesEnMemoire.Avis();
    private final NotificationsEnMemoire.Boite boite = new NotificationsEnMemoire.Boite();
    private final PlanificationEnMemoire.Competences reconnues = new PlanificationEnMemoire.Competences();
    private UUID sad;
    private IdentifiantUsager louise;


    @BeforeEach
    void preparer() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        referentiels = new ReferentielsDEssai();
        sad = UUID.randomUUID();
        organisation.enregistrerPointDeService(new PointDeService("UNITE-1", ICI, "RIMOUSKI", "CLSC de Rimouski", CLSC));
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(sad), ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "inf.b", "pilote")));
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager inscrite = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), null, null), SourceUsager.SAISIE_MANUELLE, MAINTENANT,
                "agent");
        usagers.enregistrer(inscrite);
        louise = inscrite.identifiant();
        AtomicLong compteur = new AtomicLong();
        SourcesDesHoraires horaires = new SourcesDesHoraires(new HorairesEnMemoire.Horaires(),
                new HorairesEnMemoire.Exceptions(), new HorairesEnMemoire.Absences(), organisation,
                new SocleOrganisationnelEnMemoire.Ports(), referentiels.consultation(),
                etablissement -> Clock.fixed(MAINTENANT, TORONTO), () -> new UUID(0xE1, compteur.incrementAndGet()));
        for (String membre : List.of("inf.a", "inf.b")) {
            new GererLesHoraires(horaires).fixerLHoraire(pilote, membre, new CommandeHoraire(MARDI.minusDays(1),
                    List.of(DayOfWeek.TUESDAY).stream().map(jour -> new CommandeQuart(jour, LocalTime.of(8, 0),
                            LocalTime.of(16, 0), List.of())).toList(), List.of()));
        }
        PorteeDAccesAuDossier portee = new PorteeDAccesAuDossier() {
            @Override
            public UsagerInscrit exigerLEcriture(ContexteAutorisation contexte, String permission,
                                                 IdentifiantUsager usager) {
                exiger(contexte, permission, usager);
                // Ces essais ne portent pas sur l'établissement de l'usager (C-2026-006) : tout usager y est inscrit.
                return UsagerInscrit.exiger(contexte, usager, (session, vise) -> true);
            }

            @Override
            public void exigerLAcces(ContexteAutorisation contexte, IdentifiantUsager usager, AccesAuDossier.Action action) {
                // Aucun usager hors portée dans ces essais.
            }

            @Override
            public void exiger(ContexteAutorisation contexte, String permission, IdentifiantUsager usager) {
                // Aucun usager hors portée dans ces essais.
            }
        };
        sources = new SourcesDeLaPlanification(new PlanificationEnMemoire.Interventions(),
                reconnues, organisation, referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                () -> new UUID(0xE2, compteur.incrementAndGet()),
                new SourcesDeLaPlanification.Controles(new CalculerLesDisponibilites(horaires),
                        // Seule « inf.b », parmi les membres, planifie aussi : elle est responsable de l'équipe.
                        (contexte, intervenant, permission) -> !AccesALaPlanification.PLANIFIER.equals(permission)
                                || intervenant.equals("inf.b"), etab -> RegleDesConflits.parDefaut(),
                        (contexte, lesUsagers) -> Map.of()),
                new SourcesDeLaPlanification.Dossiers(usagers, portee, new RattachementsDeLUsager() {
                    @Override
                    public boolean demandeDe(ContexteAutorisation contexte, UUID demande, IdentifiantUsager usager) {
                        return false;
                    }

                    @Override
                    public boolean planDe(ContexteAutorisation contexte, UUID plan, IdentifiantUsager usager) {
                        return false;
                    }
                }, (contexte, lesUsagers) -> lesUsagers.stream().collect(java.util.stream.Collectors.toMap(
                        usager -> usager, usager -> List.of(new ConsigneSignalee("Risque au domicile",
                                "Chien non attaché : sonner et attendre")))),
                (contexte, vise, jour) -> java.util.Optional.empty()));
        planifier = new PlanifierLesInterventions(sources);
        router = new PlanifierLesRoutes(sources, new PlanifierLesRoutes.Moteurs(adresse -> {
            geocodees.add(adresse);
            return Optional.ofNullable(ADRESSES.get(new AdresseNormalisee(adresse).valeur()));
        }, points -> {
            long[][] valeurs = new long[points.size()][points.size()];
            return new MatriceDeDeplacements(valeurs, valeurs);
        }, RoutesEnMemoire::glouton, itineraires), new PlanifierLesRoutes.Registres(lieux, routes,
                new SocleOrganisationnelEnMemoire.Ports()), NotificationsEnMemoire.ecriture(boite));
    }

    private UUID visite(String lieu, String... competences) {
        return UUID.fromString(planifier.planifier(pilote, new CommandeIntervention(sad, louise.valeur(),
                referentiels.valeur(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"),
                referentiels.valeur(ICI, ReferentielsDeLaPlanification.MODE, "VISITE_A_DOMICILE"),
                referentiels.valeur(ICI, ReferentielsDeLaPlanification.PRIORITE, "URGENTE"), lieu, 45,
                LocalTime.of(9, 0), LocalTime.of(11, 0), MARDI, null,
                List.of(competences).stream().map(code -> referentiels.valeur(ICI, ReferentielsDeLaPlanification.COMPETENCE,
                        code)).toList(), null, null)).occurrences().getFirst().identifiant());
    }

    @Test
    @DisplayName("les visites se placent; l'introuvable et l'impossible sont nommés; chaque lieu ne se géocode qu'une fois")
    void optimiser() {
        UUID erables = visite("12, rue des Érables");
        UUID inconnue = visite("1, rue Inconnue");
        String competence = referentiels.consultation().referentiel(ICI, ReferentielsDeLaPlanification.COMPETENCE)
                .valeurs().getFirst().code();
        UUID specialisee = visite("150, avenue Rouleau", competence);

        PlanifierLesRoutes.VuePlan plan = router.optimiser(pilote, sad, MARDI, null);

        assertThat(plan.version()).isEqualTo(1);
        assertThat(plan.origine()).isEqualTo("Optimisation");
        assertThat(plan.routes()).flatExtracting(PlanifierLesRoutes.VueRoute::etapes)
                .extracting(PlanifierLesRoutes.VueEtape::occurrence).containsExactly(erables.toString());
        assertThat(plan.routes().getFirst().etapes().getFirst().consignes()).as("critère 3.5 : la consigne suit la visite")
                .containsExactly(new VuesDeLaPlanification.VueConsigne("Risque au domicile",
                        "Chien non attaché : sonner et attendre"));
        assertThat(plan.routes().getFirst().departLatitude()).isEqualTo(48.4489);
        assertThat(plan.nonAffectees()).extracting(PlanifierLesRoutes.VueNonAffectee::occurrence,
                PlanifierLesRoutes.VueNonAffectee::raison).containsExactlyInAnyOrder(
                org.assertj.core.groups.Tuple.tuple(inconnue.toString(), "LIEU_INTROUVABLE"),
                org.assertj.core.groups.Tuple.tuple(specialisee.toString(), "AUCUN_INTERVENANT_COMPETENT"));

        assertThat(boite.tous()).as("critère 6.7 : l'auteur et la responsable de l'équipe sont avisés, dans "
                        + "l'application seulement").extracting(envoi -> envoi.notification().destinataire(),
                        envoi -> envoi.notification().sujet(), envoi -> envoi.notification().canal())
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple("inf.b", SujetDeNotification.INTERVENTION_A_PLANIFIER,
                                Canal.APPLICATION),
                        org.assertj.core.groups.Tuple.tuple("pilote", SujetDeNotification.INTERVENTION_A_PLANIFIER,
                                Canal.APPLICATION));

        int appels = geocodees.size();
        router.optimiser(pilote, sad, MARDI, null);
        assertThat(geocodees).as("seule l'adresse introuvable est redemandée").hasSize(appels + 1);
        assertThat(boite.tous()).as("chaque version laissant des interventions avise de nouveau").hasSize(4);
    }

    @Test
    @DisplayName("US-582 (ADR-0185) : une compétence échue au jour des routes ne qualifie plus; valide ce jour-là, "
            + "date incluse, ou sans échéance, elle qualifie")
    void competencesAEcheance() {
        String code = referentiels.consultation().referentiel(ICI, ReferentielsDeLaPlanification.COMPETENCE)
                .valeurs().getFirst().code();
        UUID specialisee = visite("150, avenue Rouleau", code);
        IdentifiantValeur requise = new IdentifiantValeur(referentiels.valeur(ICI,
                ReferentielsDeLaPlanification.COMPETENCE, code));

        reconnaitreAInfA(requise, Optional.of(MARDI));
        assertThat(router.optimiser(pilote, sad, MARDI, null).routes()).as("valide jusqu'au jour même, inclus")
                .flatExtracting(PlanifierLesRoutes.VueRoute::etapes).extracting(PlanifierLesRoutes.VueEtape::occurrence)
                .containsExactly(specialisee.toString());

        reconnaitreAInfA(requise, Optional.of(MARDI.minusDays(1)));
        PlanifierLesRoutes.VuePlan echue = router.optimiser(pilote, sad, MARDI, null);
        assertThat(echue.routes()).flatExtracting(PlanifierLesRoutes.VueRoute::etapes).isEmpty();
        assertThat(echue.nonAffectees()).extracting(PlanifierLesRoutes.VueNonAffectee::raison)
                .as("échue la veille, elle ne propose plus inf.a").containsExactly("AUCUN_INTERVENANT_COMPETENT");

        reconnaitreAInfA(requise, Optional.empty());
        assertThat(router.optimiser(pilote, sad, MARDI, null).nonAffectees()).as("sans échéance").isEmpty();
    }

    /** Reconnaît la compétence à inf.a, ou la renouvelle à cette date, comme le fait la gestion des compétences. */
    private void reconnaitreAInfA(IdentifiantValeur competence, Optional<LocalDate> valideJusquau) {
        reconnues.attribuer(new CompetenceDIntervenant(ICI, "inf.a", competence, "pilote", MAINTENANT,
                valideJusquau));
    }

    @Test
    @DisplayName("critère 6.1 (ADR-0119) : professions et prestataires externes distingués, si l'établissement le règle")
    void composition() {
        ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur infirmiere =
                new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(UUID.randomUUID());
        ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur soins = new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(
                referentiels.valeur(ICI, ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"));
        java.util.concurrent.atomic.AtomicReference<ca.vinaitsolution.telesoin.domain.route.CompositionDesRoutes> regle =
                new java.util.concurrent.atomic.AtomicReference<>(
                        ca.vinaitsolution.telesoin.domain.route.CompositionDesRoutes.LIBRE);
        PlanifierLesRoutes compose = new PlanifierLesRoutes(sources, new PlanifierLesRoutes.Moteurs(
                adresse -> Optional.ofNullable(ADRESSES.get(new AdresseNormalisee(adresse).valeur())), points -> {
                    long[][] valeurs = new long[points.size()][points.size()];
                    return new MatriceDeDeplacements(valeurs, valeurs);
                }, RoutesEnMemoire::glouton, itineraires), new PlanifierLesRoutes.Registres(lieux, routes,
                new SocleOrganisationnelEnMemoire.Ports(), new PlanifierLesRoutes.Composition(
                (contexte, intervenants) -> Map.of(
                        "inf.a", new ca.vinaitsolution.telesoin.domain.route.CompositionDesRoutes.Categorie(
                                Optional.of(infirmiere), false),
                        "inf.b", new ca.vinaitsolution.telesoin.domain.route.CompositionDesRoutes.Categorie(
                                Optional.empty(), true)), contexte -> regle.get())),
                NotificationsEnMemoire.ecriture(boite));
        visite("12, rue des Érables");

        assertThat(compose.optimiser(pilote, sad, MARDI, null).routes()).as("règles éteintes : comme avant")
                .isNotEmpty();
        regle.set(new ca.vinaitsolution.telesoin.domain.route.CompositionDesRoutes(true, true,
                Map.of(soins, Set.of(infirmiere))));
        assertThat(compose.optimiser(pilote, sad, MARDI, null).routes()).singleElement()
                .satisfies(route -> assertThat(route.intervenant()).isEqualTo("inf.a"));
        regle.set(new ca.vinaitsolution.telesoin.domain.route.CompositionDesRoutes(true, false, Map.of(soins,
                Set.of(new ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur(UUID.randomUUID())))));
        assertThat(compose.optimiser(pilote, sad, MARDI, null).nonAffectees())
                .extracting(PlanifierLesRoutes.VueNonAffectee::raison).containsExactly("AUCUN_INTERVENANT_COMPETENT");
    }

    @Test
    @DisplayName("critère 6.7 : un plan qui place tout n'avise personne")
    void planCompletSansNotification() {
        visite("12, rue des Érables");

        router.optimiser(pilote, sad, MARDI, null);

        assertThat(boite.tous()).isEmpty();
    }

    @Test
    @DisplayName("un verrou tient l'intervention chez son intervenant; la relance puis la réaffectation ajoutent des versions")
    void verrouEtVersions() {
        UUID erables = visite("12, rue des Érables");
        router.optimiser(pilote, sad, MARDI, null);

        router.verrouiller(pilote, sad, erables, "inf.b");
        PlanifierLesRoutes.VuePlan relance = router.optimiser(pilote, sad, MARDI, null);
        assertThat(relance.version()).isEqualTo(2);
        assertThat(relance.origine()).isEqualTo("Relance après verrouillage");
        assertThat(relance.verrous()).containsEntry(erables.toString(), "inf.b");
        assertThat(relance.routes()).singleElement().satisfies(route -> assertThat(route.intervenant()).isEqualTo("inf.b"));

        router.verrouiller(pilote, sad, erables, " ");
        PlanifierLesRoutes.VuePlan reaffectee = router.optimiser(pilote, sad, MARDI, "Absence de inf.b");
        assertThat(reaffectee.origine()).isEqualTo("Réaffectation");
        assertThat(reaffectee.verrous()).isEmpty();
        assertThat(router.plan(pilote, sad, MARDI)).hasValueSatisfying(vue -> assertThat(vue.version()).isEqualTo(3));
        assertThat(router.plan(pilote, sad, MARDI.plusDays(1))).isEmpty();
    }

    @Test
    @DisplayName("refus : un verrou hors de l'équipe; l'intervenante ne planifie pas les routes")
    void refus() {
        UUID erables = visite("12, rue des Érables");
        assertThatThrownBy(() -> router.verrouiller(pilote, sad, erables, "inf.inconnue"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("n'est pas membre");
        ContexteAutorisation intervenante = new ContexteAutorisation("inf.a", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
        assertThatThrownBy(() -> router.optimiser(intervenante, sad, MARDI, null)).isInstanceOf(AccesRefuse.class);
    }

    private UUID motif(String code) {
        return referentiels.valeur(ICI, ReferentielsDeLaPlanification.MOTIF_DE_TRANSFERT, code);
    }

    private void planDuJour(String intervenant, UUID... occurrences) {
        List<PlanDeRoutes.Etape> etapes = java.util.Arrays.stream(occurrences).map(occurrence ->
                new PlanDeRoutes.Etape(occurrence, MAINTENANT, MAINTENANT, 0, 0)).toList();
        routes.ajouter(new VersionDePlan(UUID.randomUUID(), ICI, new IdentifiantEquipe(sad), MARDI,
                routes.versions.size() + 1, VersionDePlan.Origine.OPTIMISATION, "pilote", MAINTENANT, null,
                new PlanDeRoutes(List.of(new PlanDeRoutes.Route(intervenant, etapes, 0, 0)), List.of())));
    }

    private void assigner(UUID occurrence, String... intervenants) {
        new AssignerLesIntervenants(sources).assigner(pilote, occurrence.toString(),
                new AssignerLesIntervenants.CommandeAssignation(List.of(intervenants), false, "essai"));
    }

    private Set<String> intervenantsDe(UUID occurrence) {
        return sources.interventions().occurrence(pilote, occurrence).orElseThrow().intervenants();
    }

    @org.junit.jupiter.api.Nested
    @DisplayName("appliquer le plan aux assignations et aviser (critère 6.5, ADR-0069)")
    class Application {

        private final ContexteAutorisation infA = new ContexteAutorisation("inf.a", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));
        private final ContexteAutorisation infB = new ContexteAutorisation("inf.b", ICI, Set.of(),
                EnumSet.of(Role.ROLE_TS_INTERVENANT));

        private AppliquerLePlanDeRoutes.VueApplication appliquer(String precision) {
            return appliquer(precision, null);
        }

        private AppliquerLePlanDeRoutes.VueApplication appliquer(String precision, String acceptation) {
            return new AppliquerLePlanDeRoutes(sources, routes, avisEmis, NotificationsEnMemoire.ecriture(boite))
                    .appliquer(pilote, sad,
                    new AppliquerLePlanDeRoutes.CommandeApplication(MARDI, motif("ABSENCE_DE_L_INTERVENANT"),
                            precision, acceptation));
        }

        @Test
        @DisplayName("confiée, réaffectée avec retrait motivé, inchangée, conjointe : chaque intervenant touché est avisé")
        void appliquer() {
            UUID libre = visite("12, rue des Érables");
            UUID deB = visite("150, avenue Rouleau");
            UUID sienne = visite("12, rue des Érables");
            UUID conjointe = visite("150, avenue Rouleau");
            assigner(deB, "inf.b");
            assigner(sienne, "inf.a");
            assigner(conjointe, "inf.b", "pilote");
            planDuJour("inf.a", libre, deB, sienne, conjointe, UUID.randomUUID());

            assertThatThrownBy(() -> appliquer("inf.b malade")).isInstanceOf(AssignationRefusee.class);
            assertThat(avisEmis.tous).isEmpty();

            AppliquerLePlanDeRoutes.VueApplication vue = appliquer("inf.b malade", "Plan validé au téléphone");

            assertThat(vue.version()).isEqualTo(1);
            assertThat(intervenantsDe(libre)).containsExactly("inf.a");
            assertThat(intervenantsDe(deB)).containsExactly("inf.a");
            assertThat(sources.interventions().occurrence(pilote, deB).orElseThrow().retraits())
                    .extracting(Retrait::intervenant).containsExactly("inf.b");
            assertThat(intervenantsDe(conjointe)).containsExactlyInAnyOrder("inf.b", "pilote");
            assertThat(vue.changements()).extracting(AppliquerLePlanDeRoutes.VueChangement::sortant)
                    .containsExactly(null, "inf.b");
            assertThat(vue.maintenues()).extracting(AppliquerLePlanDeRoutes.VueMaintien::raison)
                    .containsExactly("CONJOINTE", "INTROUVABLE");
            assertThat(vue.avisEmis()).isEqualTo(3);
            assertThat(vue.avertissementsAcceptes()).isNotEmpty();
            assertThat(boite.tous()).as("critère 6.5 : une notification par intervenant avisé et par canal, sans nom "
                            + "d'usager").extracting(envoi -> envoi.notification().destinataire(),
                            envoi -> envoi.notification().canal(), envoi -> envoi.notification().titre())
                    .containsExactlyInAnyOrder(
                            org.assertj.core.groups.Tuple.tuple("inf.a", Canal.APPLICATION, "Votre tournée a changé"),
                            org.assertj.core.groups.Tuple.tuple("inf.a", Canal.MOBILE, "Votre tournée a changé"),
                            org.assertj.core.groups.Tuple.tuple("inf.b", Canal.APPLICATION, "Votre tournée a changé"),
                            org.assertj.core.groups.Tuple.tuple("inf.b", Canal.MOBILE, "Votre tournée a changé"));

            List<ConsulterMesAvisDAffectation.VueAvis> deA = new ConsulterMesAvisDAffectation(sources, avisEmis)
                    .mesAvis(infA);
            assertThat(deA).hasSize(2).allMatch(avis -> avis.nature().equals("CONFIEE"));
            assertThat(deA.getFirst().motif())
                    .isEqualTo("Plan de routes — Absence de l'intervenant : inf.b malade");
            assertThat(deA.getFirst().debut()).startsWith("2026-11-24T09:00");
            List<ConsulterMesAvisDAffectation.VueAvis> deB2 = new ConsulterMesAvisDAffectation(sources, avisEmis)
                    .mesAvis(infB);
            assertThat(deB2).singleElement().satisfies(avis -> {
                assertThat(avis.natureEnClair()).isEqualTo("Intervention qui vous est retirée");
                assertThat(avis.par()).isEqualTo("pilote");
                assertThat(avis.prisEnConnaissance()).isFalse();
            });
        }

        @Test
        @DisplayName("prendre connaissance de son avis, une fois; l'avis d'un autre est introuvable")
        void prendreConnaissance() {
            UUID libre = visite("12, rue des Érables");
            planDuJour("inf.a", libre);
            appliquer(null);
            ConsulterMesAvisDAffectation mesAvis = new ConsulterMesAvisDAffectation(sources, avisEmis);
            UUID sien = UUID.fromString(mesAvis.mesAvis(infA).getFirst().identifiant());

            assertThat(mesAvis.prendreConnaissance(infA, sien).prisEnConnaissance()).isTrue();
            assertThat(mesAvis.prendreConnaissance(infA, sien).prisEnConnaissance()).isTrue();
            assertThat(mesAvis.mesAvis(infA).getFirst().motif()).isEqualTo("Plan de routes — Absence de l'intervenant");
            assertThatThrownBy(() -> mesAvis.prendreConnaissance(infB, sien))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> mesAvis.prendreConnaissance(infA, UUID.randomUUID()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("rien à changer : aucun avis; un plan absent, un jour ou un motif manquant sont refusés")
        void refus() {
            UUID sienne = visite("12, rue des Érables");
            AppliquerLePlanDeRoutes appliquer = new AppliquerLePlanDeRoutes(sources, routes, avisEmis,
                    NotificationsEnMemoire.ecriture(boite));
            assertThatThrownBy(() -> appliquer(null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("optimisez d'abord les routes");
            assertThatThrownBy(() -> appliquer.appliquer(pilote, sad, null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("jour");
            assertThatThrownBy(() -> appliquer.appliquer(pilote, sad,
                    new AppliquerLePlanDeRoutes.CommandeApplication(null, null, null, null)))
                    .isInstanceOf(RegleMetierViolee.class);
            assigner(sienne, "inf.a");
            planDuJour("inf.a", sienne);
            assertThatThrownBy(() -> appliquer.appliquer(pilote, sad,
                    new AppliquerLePlanDeRoutes.CommandeApplication(MARDI, null, null, null)))
                    .isInstanceOf(RegleMetierViolee.class);

            assertThat(appliquer(null).avisEmis()).isZero();
            assertThat(avisEmis.tous).isEmpty();
            assertThat(boite.tous()).as("aucun avis, aucune notification").isEmpty();
        }

        @Test
        @DisplayName("un conflit bloquant refuse le tout : rien n'est écrit, aucun avis")
        void conflit() {
            String competence = referentiels.consultation().referentiel(ICI, ReferentielsDeLaPlanification.COMPETENCE)
                    .valeurs().getFirst().code();
            UUID specialisee = visite("150, avenue Rouleau", competence);
            planDuJour("inf.b", specialisee);

            assertThatThrownBy(() -> appliquer(null)).isInstanceOf(AssignationRefusee.class);
            assertThat(intervenantsDe(specialisee)).isEmpty();
            assertThat(avisEmis.tous).isEmpty();
        }

        @Test
        @DisplayName("US-585 : le blocage s'offre à la dérogation; demandée et motivée, le plan s'applique, le conflit "
                + "levé consigné avec sa gravité et nommé au journal")
        void derogation() {
            String competence = referentiels.consultation().referentiel(ICI, ReferentielsDeLaPlanification.COMPETENCE)
                    .valeurs().getFirst().code();
            UUID specialisee = visite("150, avenue Rouleau", competence);
            planDuJour("inf.b", specialisee);
            AssignationRefusee offerte = org.assertj.core.api.Assertions.catchThrowableOfType(AssignationRefusee.class,
                    () -> appliquer(null));
            assertThat(offerte.estDerogeable()).isTrue();
            AssignationRefusee sansMotif = org.assertj.core.api.Assertions.catchThrowableOfType(
                    AssignationRefusee.class, () -> appliquerParDerogation(null));
            assertThat(sansMotif.estDerogeable()).as("une dérogation sans motif ne lève rien").isTrue();
            assertThat(intervenantsDe(specialisee)).isEmpty();

            AppliquerLePlanDeRoutes.VueApplication faite = appliquerParDerogation("Seule disponible ce jour");

            assertThat(intervenantsDe(specialisee)).containsExactly("inf.b");
            assertThat(faite.avertissementsAcceptes()).extracting(conflit -> conflit.gravite()).contains("BLOCAGE");
            assertThat(faite.precisionAuJournal()).startsWith("Dérogation, conflits levés : inf.b ");
        }

        private AppliquerLePlanDeRoutes.VueApplication appliquerParDerogation(String acceptation) {
            return new AppliquerLePlanDeRoutes(sources, routes, avisEmis, NotificationsEnMemoire.ecriture(boite))
                    .appliquer(pilote, sad, new AppliquerLePlanDeRoutes.CommandeApplication(MARDI,
                            motif("ABSENCE_DE_L_INTERVENANT"), null, acceptation, true));
        }

        @Test
        @DisplayName("une intervenante n'applique pas un plan")
        void permission() {
            assertThatThrownBy(() -> new AppliquerLePlanDeRoutes(sources, routes, avisEmis,
                    NotificationsEnMemoire.ecriture(boite)).appliquer(infA, sad,
                    new AppliquerLePlanDeRoutes.CommandeApplication(MARDI, motif("AUTRE"), null, null)))
                    .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("route exécutée et motifs des écarts (critère 6.6)")
    class Execution {

        private final Map<UUID, ca.vinaitsolution.telesoin.domain.horaire.Intervalle> reelles = new HashMap<>();
        private final RoutesEnMemoire.Justifications justifications = new RoutesEnMemoire.Justifications();
        private SuivreLaRouteExecutee suivre;
        private UUID erables;

        @BeforeEach
        void planifier() {
            suivre = new SuivreLaRouteExecutee(sources, routes, (contexte, occurrences) -> reelles, justifications,
                    etablissement -> java.time.Duration.ofMinutes(15));
            erables = visite("12, rue des Érables");
            router.optimiser(pilote, sad, MARDI, null);
        }

        private void faite(int heure, int minute) {
            Instant debut = MARDI.atTime(heure, minute).atZone(TORONTO).toInstant();
            reelles.put(erables, new ca.vinaitsolution.telesoin.domain.horaire.Intervalle(debut,
                    debut.plusSeconds(2400)));
        }

        private UUID motif(String code) {
            return referentiels.valeur(ICI, ReferentielsDeLaPlanification.MOTIF_D_ECART_DE_ROUTE, code);
        }

        private SuivreLaRouteExecutee.VueEtapeExecutee etape(SuivreLaRouteExecutee.VueExecution vue) {
            return vue.routes().getFirst().etapes().getFirst();
        }

        @Test
        @DisplayName("une visite non faite est non constatée; faite en retard, elle se justifie, et la plus récente fait foi")
        void justifier() {
            SuivreLaRouteExecutee.VueExecution vue = suivre.executee(pilote, sad, MARDI);
            assertThat(vue.version()).isEqualTo(1);
            assertThat(vue.jour()).isEqualTo("2026-11-24");
            assertThat(vue.toleranceMinutes()).isEqualTo(15);
            assertThat(etape(vue).ponctualite()).isEqualTo("NON_CONSTATEE");
            assertThat(etape(vue).lieu()).isEqualTo("12, rue des Érables");
            assertThat(etape(vue).arriveePrevue()).isEqualTo("2026-11-24T09:00");
            assertThat(etape(vue).arriveeReelle()).isNull();
            assertThat(vue.routes().getFirst().ecartsNonJustifies()).isEqualTo(1);

            faite(9, 40);
            vue = suivre.executee(pilote, sad, MARDI);
            assertThat(etape(vue)).extracting(SuivreLaRouteExecutee.VueEtapeExecutee::ponctualite,
                    SuivreLaRouteExecutee.VueEtapeExecutee::ecartMinutes,
                    SuivreLaRouteExecutee.VueEtapeExecutee::arriveeReelle,
                    SuivreLaRouteExecutee.VueEtapeExecutee::departReel,
                    SuivreLaRouteExecutee.VueEtapeExecutee::rangReel)
                    .containsExactly("EN_RETARD", 40L, "2026-11-24T09:40", "2026-11-24T10:20", 1);

            suivre.justifier(pilote, sad, new SuivreLaRouteExecutee.CommandeJustification(MARDI, erables,
                    motif("CIRCULATION"), "Pont fermé"));
            vue = suivre.justifier(pilote, sad, new SuivreLaRouteExecutee.CommandeJustification(MARDI, erables,
                    motif("URGENCE_CHEZ_UN_USAGER"), null));

            assertThat(etape(vue).justification()).extracting(SuivreLaRouteExecutee.VueJustification::motif,
                    SuivreLaRouteExecutee.VueJustification::precision, SuivreLaRouteExecutee.VueJustification::par)
                    .containsExactly("Urgence chez un usager", null, "pilote");
            assertThat(vue.routes().getFirst().ecartsNonJustifies()).isZero();
            assertThat(justifications.toutes).as("en ajout seul : la première reste").hasSize(2);
        }

        @Test
        @DisplayName("refuse ce qui n'est pas un écart du plan du jour, et un motif inconnu")
        void refus() {
            faite(9, 5);
            UUID circulation = motif("CIRCULATION");
            assertThatThrownBy(() -> suivre.justifier(pilote, sad, new SuivreLaRouteExecutee.CommandeJustification(
                    MARDI, erables, circulation, null))).hasMessageContaining("aucun écart à justifier");
            assertThatThrownBy(() -> suivre.justifier(pilote, sad, new SuivreLaRouteExecutee.CommandeJustification(
                    MARDI, UUID.randomUUID(), circulation, null))).hasMessageContaining("pas sur le plan");
            assertThatThrownBy(() -> suivre.justifier(pilote, sad, null)).hasMessageContaining("Choisissez");
            assertThatThrownBy(() -> suivre.executee(pilote, sad, null)).hasMessageContaining("jour de la route");
            assertThatThrownBy(() -> suivre.executee(pilote, sad, MARDI.plusDays(1)))
                    .hasMessageContaining("Aucun plan de routes");
            faite(10, 30);
            assertThatThrownBy(() -> suivre.justifier(pilote, sad, new SuivreLaRouteExecutee.CommandeJustification(
                    MARDI, erables, UUID.randomUUID(), null))).isInstanceOf(RuntimeException.class);
            assertThat(justifications.toutes).isEmpty();
        }

        @Test
        @DisplayName("ADR-0207 : éteint par défaut, aucun tracé exécuté; la route planifiée garde le sien")
        void traceEteinte() {
            faite(9, 40);
            SuivreLaRouteExecutee.VueExecution vue = suivre.executee(pilote, sad, MARDI);

            assertThat(vue.traceRecueillie()).isFalse();
            assertThat(vue.routes().getFirst().tracePlanifie()).isNotBlank();
            assertThat(vue.routes().getFirst().traceExecutee()).isNull();
        }

        @Test
        @DisplayName("ADR-0207 : allumé, le tracé exécuté se borne à la tournée — du début de la première visite à la fin "
                + "de la dernière")
        void traceAllumee() {
            RoutesEnMemoire.TracesExecutees traces = new RoutesEnMemoire.TracesExecutees();
            java.util.concurrent.atomic.AtomicReference<ReglesDeLaTraceExecutee> reglage =
                    new java.util.concurrent.atomic.AtomicReference<>(new ReglesDeLaTraceExecutee(true, 30, 50));
            SuivreLaRouteExecutee tracee = new SuivreLaRouteExecutee(sources, routes,
                    (contexte, occurrences) -> reelles, justifications, etablissement -> java.time.Duration
                    .ofMinutes(15), new SuivreLaRouteExecutee.TracesDesRoutes(traces, etablissement -> reglage.get()));
            traces.ajouter(pilote, "inf.a", MARDI, java.util.stream.Stream.of(9 * 60 + 30, 9 * 60 + 45, 10 * 60 + 10,
                    10 * 60 + 30).map(minutes -> new PositionDeTrace(MARDI.atStartOfDay(TORONTO).toInstant()
                    .plusSeconds(minutes * 60L), new Coordonnees(48.43 + minutes / 100_000d, -68.54))).toList());

            SuivreLaRouteExecutee.VueExecution sansVisite = tracee.executee(pilote, sad, MARDI);
            assertThat(sansVisite.traceRecueillie()).isTrue();
            assertThat(sansVisite.routes().getFirst().traceExecutee()).as("sans visite faite, pas de tournée").isNull();

            faite(9, 40);
            SuivreLaRouteExecutee.VueTraceExecutee trace = tracee.executee(pilote, sad, MARDI).routes().getFirst()
                    .traceExecutee();
            assertThat(trace.positions()).isEqualTo(2);
            assertThat(trace.premiere()).isEqualTo("2026-11-24T09:45");
            assertThat(trace.derniere()).isEqualTo("2026-11-24T10:10");
            assertThat(Polyligne.decoder(trace.polyligne())).hasSize(2);

            reglage.set(ReglesDeLaTraceExecutee.eteinte());
            assertThat(tracee.executee(pilote, sad, MARDI).routes().getFirst().traceExecutee())
                    .as("éteint, rien n'est lu, même ce qui avait été recueilli").isNull();
        }

        @Test
        @DisplayName("la tolérance se lit dans les paramètres du module; à défaut, 15 minutes")
        void tolerance() {
            ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules catalogue =
                    ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules.constituer(List.of(
                            ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule.declarer(
                                    RegleDesConflitsDeLEtablissement.MODULE, "1", Set.of(), Set.of("planification"),
                                    false).avecParametres(ca.vinaitsolution.telesoin.domain.plateforme
                                    .ChampDeConfiguration.entier(SuivreLaRouteExecutee.PARAMETRE_TOLERANCE, 0, 240,
                                            SuivreLaRouteExecutee.TOLERANCE_PAR_DEFAUT))));
            java.time.Clock horloge = java.time.Clock.fixed(MAINTENANT, TORONTO);
            ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai fixes =
                    new ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai(horloge).avec(ICI,
                            RegleDesConflitsDeLEtablissement.MODULE, SuivreLaRouteExecutee.PARAMETRE_TOLERANCE, "30");
            assertThat(SuivreLaRouteExecutee.toleranceSelon(new ca.vinaitsolution.telesoin.application.plateforme
                    .ParametresDEtablissement(catalogue, fixes, horloge)).apply(ICI)).hasMinutes(30);
            assertThat(SuivreLaRouteExecutee.toleranceSelon(new ca.vinaitsolution.telesoin.application.plateforme
                    .ParametresDEtablissement(catalogue, new ca.vinaitsolution.telesoin.application.doubles
                    .ParametresDEssai(horloge), horloge)).apply(ICI)).hasMinutes(15);
        }
    }

    @Nested
    @DisplayName("anomalies de planification signalées aux responsables (critère 6.7)")
    class Anomalies {

        @Test
        @DisplayName("non assignée, impossible à placer avec sa raison, chevauchement d'un intervenant; période bornée")
        void signaler() {
            SignalerLesAnomaliesDePlanification signaler = new SignalerLesAnomaliesDePlanification(sources, routes);
            UUID erables = visite("12, rue des Érables");
            UUID inconnue = visite("1, rue Inconnue");
            UUID premiere = visite("150, avenue Rouleau");
            UUID seconde = visite("150, avenue Rouleau");
            router.optimiser(pilote, sad, MARDI, null);
            assigner(premiere, "inf.a");
            assigner(seconde, "inf.a");

            SignalerLesAnomaliesDePlanification.VueAnomalies vue = signaler.anomalies(pilote, sad, MARDI, MARDI);

            assertThat(vue.du()).isEqualTo("2026-11-24");
            assertThat(vue.anomalies()).extracting(SignalerLesAnomaliesDePlanification.VueAnomalie::occurrence,
                    SignalerLesAnomaliesDePlanification.VueAnomalie::nature).containsExactlyInAnyOrder(
                    org.assertj.core.groups.Tuple.tuple(erables.toString(), "NON_ASSIGNEE"),
                    org.assertj.core.groups.Tuple.tuple(inconnue.toString(), "IMPOSSIBLE_A_PLACER"),
                    org.assertj.core.groups.Tuple.tuple(seconde.toString(), "CHEVAUCHEMENT"));
            assertThat(vue.anomalies()).filteredOn(une -> une.nature().equals("IMPOSSIBLE_A_PLACER")).singleElement()
                    .satisfies(une -> {
                        assertThat(une.raison()).isNotBlank();
                        assertThat(une.lieu()).isEqualTo("1, rue Inconnue");
                        assertThat(une.debut()).isEqualTo("2026-11-24T09:00");
                    });
            assertThat(vue.anomalies()).filteredOn(une -> une.nature().equals("CHEVAUCHEMENT")).singleElement()
                    .satisfies(une -> {
                        assertThat(une.intervenant()).isEqualTo("inf.a");
                        assertThat(une.autre()).isEqualTo("2026-11-24T09:00");
                        assertThat(une.enClair()).contains("chevauchent");
                    });
            assertThat(signaler.anomalies(pilote, sad, null, null).au()).as("sept jours à compter d'aujourd'hui")
                    .isEqualTo("2026-11-29");
            assertThat(signaler.anomalies(pilote, sad, MARDI.plusDays(1), null).anomalies()).isEmpty();
            assertThatThrownBy(() -> signaler.anomalies(pilote, sad, MARDI, MARDI.minusDays(1)))
                    .hasMessageContaining("31 jours");
            assertThatThrownBy(() -> signaler.anomalies(pilote, sad, MARDI, MARDI.plusDays(31)))
                    .hasMessageContaining("31 jours");
        }
    }

    @Nested
    @DisplayName("tracé des routes sur le réseau routier (critères 6.3, 6.6; ADR-0104)")
    class Trace {

        private final Coordonnees depart = ADRESSES.get(new AdresseNormalisee(CLSC).valeur());
        private final Coordonnees erables = ADRESSES.get(new AdresseNormalisee("12, rue des Érables").valeur());

        @Test
        @DisplayName("chaque route optimisée porte son tracé — départ, visites dans l'ordre, retour —, gardé avec la version")
        void optimiser() {
            visite("12, rue des Érables");

            PlanifierLesRoutes.VuePlan plan = router.optimiser(pilote, sad, MARDI, null);

            TraceDeRoute garde = routes.versions.getLast().plan().routes().getFirst().trace().orElseThrow();
            assertThat(garde.passages()).containsExactly(depart, erables, depart);
            assertThat(plan.routes().getFirst().trace()).isEqualTo(garde.polyligne());
            assertThat(Polyligne.decoder(plan.routes().getFirst().trace())).containsExactly(depart, erables, depart);
            assertThat(router.plan(pilote, sad, MARDI).orElseThrow().routes().getFirst().trace())
                    .as("la relecture rend le tracé gardé, sans recalcul").isEqualTo(garde.polyligne());
            assertThat(itineraires.tracesDemandes).hasSize(1);
        }

        @Test
        @DisplayName("une route reprise telle quelle garde son tracé; une route sans intervenant disponible ou à une visite "
                + "disparue reste sans tracé, et la carte la relie en segments")
        void modifier() {
            UUID premiere = visite("12, rue des Érables");
            UUID seconde = visite("150, avenue Rouleau");
            PlanDeRoutes.Etape etape = new PlanDeRoutes.Etape(premiere, MAINTENANT, MAINTENANT, 0, 0);
            TraceDeRoute ancien = new TraceDeRoute(Polyligne.encoder(List.of(depart, erables)), List.of(depart, erables));
            routes.ajouter(new VersionDePlan(UUID.randomUUID(), ICI, new IdentifiantEquipe(sad), MARDI, 1,
                    VersionDePlan.Origine.OPTIMISATION, "pilote", MAINTENANT, null, new PlanDeRoutes(List.of(
                    new PlanDeRoutes.Route("inf.absente", List.of(etape), 0, 0),
                    new PlanDeRoutes.Route("inf.a", List.of(new PlanDeRoutes.Etape(UUID.randomUUID(), MAINTENANT,
                            MAINTENANT, 0, 0)), 0, 0),
                    new PlanDeRoutes.Route("inf.c", List.of(etape), 0, 0, java.util.Optional.of(ancien))),
                    List.of())));

            PlanifierLesRoutes.VuePlan modifie = router.modifier(pilote, sad, MARDI, "inf.b", List.of(seconde), null);

            assertThat(modifie.routes()).extracting(PlanifierLesRoutes.VueRoute::intervenant,
                    PlanifierLesRoutes.VueRoute::trace).containsExactlyInAnyOrder(
                    org.assertj.core.groups.Tuple.tuple("inf.b", Polyligne.encoder(List.of(depart,
                            ADRESSES.get(new AdresseNormalisee("150, avenue Rouleau").valeur()), depart))),
                    org.assertj.core.groups.Tuple.tuple("inf.absente", null),
                    org.assertj.core.groups.Tuple.tuple("inf.a", null),
                    org.assertj.core.groups.Tuple.tuple("inf.c", ancien.polyligne()));
            assertThat(itineraires.tracesDemandes).as("seule la route modifiée est retracée").hasSize(1);
        }
    }

    @Nested
    @DisplayName("reprise des tracés manquants des plans antérieurs au tracé (critère 6.3; ADR-0144)")
    class Reprise {

        private final Coordonnees depart = ADRESSES.get(new AdresseNormalisee(CLSC).valeur());
        private final Coordonnees erables = ADRESSES.get(new AdresseNormalisee("12, rue des Érables").valeur());
        private final ContexteAutorisation exploitation = new ContexteAutorisation("exploitation", ICI, Set.of(),
                EnumSet.noneOf(Role.class), Set.of(ReconstituerLesTraces.PERMISSION, AccesALaPlanification.EQUIPE));
        private final RoutesEnMemoire.Traces traces = new RoutesEnMemoire.Traces(routes);
        private final SocleOrganisationnelEnMemoire.Ports ports = new SocleOrganisationnelEnMemoire.Ports();
        private final List<ca.vinaitsolution.telesoin.domain.tenant.Etablissement> etablissements = new ArrayList<>();

        /** Un plan d'avant le tracé : planifié alors que le moteur ne savait pas tracer. */
        private void planAnterieurAuTrace() {
            new PlanifierLesRoutes(sources, new PlanifierLesRoutes.Moteurs(
                    adresse -> Optional.ofNullable(ADRESSES.get(new AdresseNormalisee(adresse).valeur())), points -> {
                        long[][] valeurs = new long[points.size()][points.size()];
                        return new MatriceDeDeplacements(valeurs, valeurs);
                    }, RoutesEnMemoire::glouton, passages -> Optional.empty()),
                    new PlanifierLesRoutes.Registres(lieux, routes, new SocleOrganisationnelEnMemoire.Ports()),
                    NotificationsEnMemoire.ecriture(boite)).optimiser(pilote, sad, MARDI, null);
        }

        private ReconstituerLesTraces reprise(ReconstituerLesTraces.ServiceDItineraires service, int lot) {
            return reprise(service, lot, traces);
        }

        private ReconstituerLesTraces reprise(ReconstituerLesTraces.ServiceDItineraires service, int lot,
                                              ca.vinaitsolution.telesoin.domain.route.DepotTracesReconstituees depot) {
            return new ReconstituerLesTraces(sources, new ReconstituerLesTraces.Registres(depot, lieux, ports,
                    new ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements() {
                        @Override
                        public List<ca.vinaitsolution.telesoin.domain.tenant.Etablissement> tous() {
                            return etablissements;
                        }

                        @Override
                        public Optional<ca.vinaitsolution.telesoin.domain.tenant.Etablissement> parIdentifiant(
                                IdentifiantEtablissement identifiant) {
                            return Optional.empty();
                        }

                        @Override
                        public void enregistrer(ca.vinaitsolution.telesoin.domain.tenant.Etablissement etablissement) {
                            etablissements.add(etablissement);
                        }
                    }), service, new ca.vinaitsolution.telesoin.domain.route.TailleDeLot(lot));
        }

        @Test
        @DisplayName("le tracé manquant est reconstitué, la route planifiée ne change pas, et l'écran dit quand")
        void reconstituer() {
            visite("12, rue des Érables");
            planAnterieurAuTrace();
            VersionDePlan planifiee = routes.versions.getLast();
            assertThat(router.plan(pilote, sad, MARDI).orElseThrow().routes().getFirst().trace()).isNull();

            ReconstituerLesTraces.VueBilan bilan = reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires), 100)
                    .reconstituer(exploitation);

            assertThat(bilan.statut()).isEqualTo("TERMINEE");
            assertThat(bilan.declencheur()).isEqualTo("EXPLOITATION");
            assertThat(bilan.reconstituees()).isEqualTo(1);
            assertThat(itineraires.tracesDemandes).containsExactly(List.of(depart, erables, depart));
            PlanifierLesRoutes.VueRoute route = router.plan(pilote, sad, MARDI).orElseThrow().routes().getFirst();
            assertThat(Polyligne.decoder(route.trace())).containsExactly(depart, erables, depart);
            assertThat(route.traceReconstitueLe()).isEqualTo(MAINTENANT.toString());
            assertThat(routes.versions).as("aucune version ajoutée ni réécrite").containsExactly(planifiee);
            assertThat(traces.journal).singleElement().satisfies(journalise -> {
                assertThat(journalise.par()).isEqualTo("exploitation");
                assertThat(journalise.compte().reconstituees()).isEqualTo(1);
            });

            ReconstituerLesTraces.VueBilan encore = reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires),
                    100).reconstituer(exploitation);
            assertThat(encore.reconstituees()).as("idempotente : rien ne se reprend deux fois").isZero();
            assertThat(encore.statut()).isEqualTo("TERMINEE");
            assertThat(itineraires.tracesDemandes).hasSize(1);
            assertThat(traces.journal).hasSize(2);
        }

        @Test
        @DisplayName("sans service d'itinéraires, la reprise ne fait rien et le dit")
        void sansMoteur() {
            visite("12, rue des Érables");
            planAnterieurAuTrace();

            ReconstituerLesTraces.VueBilan bilan = reprise(ReconstituerLesTraces.ServiceDItineraires.absent(), 100)
                    .reconstituer(exploitation);

            assertThat(bilan.statut()).isEqualTo("MOTEUR_ABSENT");
            assertThat(bilan.reconstituees() + bilan.sansChemin() + bilan.lieuxInconnus()).isZero();
            assertThat(traces.consignees).isEmpty();
            assertThat(traces.journal).singleElement().satisfies(journalise ->
                    assertThat(journalise.statut()).isEqualTo(
                            ca.vinaitsolution.telesoin.domain.route.BilanDeReprise.Statut.MOTEUR_ABSENT));
        }

        @Test
        @DisplayName("par lots bornés : un lot plein est à poursuivre, le suivant reprend où le premier s'est arrêté")
        void parLots() {
            visite("12, rue des Érables");
            planAnterieurAuTrace();
            planAnterieurAuTrace();

            ReconstituerLesTraces.VueBilan premier = reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires),
                    1).reconstituer(exploitation);
            ReconstituerLesTraces.VueBilan second = reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires),
                    1).reconstituer(exploitation);
            ReconstituerLesTraces.VueBilan dernier = reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires),
                    1).reconstituer(exploitation);

            assertThat(premier.statut()).isEqualTo("A_POURSUIVRE");
            assertThat(second.statut()).isEqualTo("A_POURSUIVRE");
            assertThat(dernier.statut()).isEqualTo("TERMINEE");
            assertThat(traces.consignees).extracting(ca.vinaitsolution.telesoin.domain.route.ReconstitutionDeTrace::version)
                    .containsExactly(routes.versions.get(0).identifiant(), routes.versions.get(1).identifiant());
        }

        @Test
        @DisplayName("un moteur qui cesse de répondre arrête le passage sans rien consigner; le suivant reprend")
        void moteurEnDefaut() {
            visite("12, rue des Érables");
            planAnterieurAuTrace();

            ReconstituerLesTraces.VueBilan arrete = reprise(ReconstituerLesTraces.ServiceDItineraires.de(passages -> {
                throw new IllegalStateException("Le moteur d'itinéraires ne répond pas.");
            }), 100).reconstituer(exploitation);
            assertThat(arrete.statut()).isEqualTo("MOTEUR_EN_DEFAUT");
            assertThat(traces.consignees).isEmpty();

            assertThat(reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires), 100).reconstituer(exploitation)
                    .reconstituees()).isEqualTo(1);
        }

        @Test
        @DisplayName("sans chemin sur le réseau, ou un lieu non localisé : consignée sans tracé, jamais inventée")
        void sansTrace() {
            visite("12, rue des Érables");
            planAnterieurAuTrace();
            assertThat(reprise(ReconstituerLesTraces.ServiceDItineraires.de(passages -> Optional.empty()), 100)
                    .reconstituer(exploitation).sansChemin()).isEqualTo(1);

            planAnterieurAuTrace();
            lieux.retenus.remove(new AdresseNormalisee("12, rue des Érables").valeur());
            int geocodeesAvant = geocodees.size();
            ReconstituerLesTraces.VueBilan inconnus = reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires),
                    100).reconstituer(exploitation);
            assertThat(inconnus.lieuxInconnus()).isEqualTo(1);
            assertThat(itineraires.tracesDemandes).as("aucun lieu ne s'invente : le moteur n'est pas appelé").isEmpty();
            assertThat(geocodees).as("ni le géocodeur").hasSize(geocodeesAvant);
            assertThat(router.plan(pilote, sad, MARDI).orElseThrow().routes().getFirst().traceReconstitueLe()).isNull();
        }

        @Test
        @DisplayName("le départ suit le port d'attache de l'intervenant; une équipe ou un départ introuvable, rien")
        void depart() {
            visite("12, rue des Érables");
            planAnterieurAuTrace();
            sources.organisation().enregistrerPointDeService(new PointDeService("UNITE-2", ICI, "RIMOUSKI",
                    "Antenne sans adresse", " "));
            String intervenant = routes.versions.getLast().plan().routes().getFirst().intervenant();
            ports.enregistrer(new ca.vinaitsolution.telesoin.domain.organisation.PortDAttache(ICI, intervenant,
                    "UNITE-2"));
            routes.ajouter(new VersionDePlan(UUID.randomUUID(), ICI, new IdentifiantEquipe(UUID.randomUUID()), MARDI, 1,
                    VersionDePlan.Origine.OPTIMISATION, "pilote", MAINTENANT, null, new PlanDeRoutes(List.of(
                    new PlanDeRoutes.Route("inf.ailleurs", List.of(), 0, 0)), List.of())));

            ReconstituerLesTraces.VueBilan bilan = reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires),
                    100).reconstituer(exploitation);

            assertThat(bilan.lieuxInconnus()).as("antenne sans adresse; équipe disparue").isEqualTo(2);
            assertThat(itineraires.tracesDemandes).isEmpty();
        }

        @Test
        @DisplayName("une route déjà consignée par une reprise concurrente ne se compte pas deux fois")
        void concurrente() {
            visite("12, rue des Érables");
            planAnterieurAuTrace();
            ca.vinaitsolution.telesoin.domain.route.DepotTracesReconstituees devancee =
                    new ca.vinaitsolution.telesoin.domain.route.DepotTracesReconstituees() {
                        @Override
                        public List<ca.vinaitsolution.telesoin.domain.route.RouteSansTrace> sansTrace(
                                ContexteAutorisation contexte, ca.vinaitsolution.telesoin.domain.route.TailleDeLot lot) {
                            return traces.sansTrace(contexte, lot);
                        }

                        @Override
                        public boolean consigner(ContexteAutorisation contexte,
                                                 ca.vinaitsolution.telesoin.domain.route.ReconstitutionDeTrace faite) {
                            return false;
                        }

                        @Override
                        public void journaliser(ca.vinaitsolution.telesoin.domain.route.BilanDeReprise bilan) {
                            traces.journaliser(bilan);
                        }
                    };

            assertThat(reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires), 100, devancee)
                    .reconstituer(exploitation).reconstituees()).isZero();
        }

        @Test
        @DisplayName("refus par défaut : ni le pilotage ni aucun rôle de départ ne lance la reprise sans la permission")
        void permission() {
            ReconstituerLesTraces reprise = reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires), 100);
            assertThatThrownBy(() -> reprise.reconstituer(pilote)).isInstanceOf(AccesRefuse.class)
                    .hasMessageContaining(ReconstituerLesTraces.PERMISSION);
            assertThatThrownBy(() -> reprise.reconstituer(new ContexteAutorisation("admin", ICI, Set.of(),
                    EnumSet.allOf(Role.class)))).isInstanceOf(AccesRefuse.class);
            assertThat(traces.journal).isEmpty();
        }

        @Test
        @DisplayName("l'ordonnanceur reprend chaque établissement actif, et lui seul")
        void ordonnanceur() {
            visite("12, rue des Érables");
            planAnterieurAuTrace();
            etablissements.add(ca.vinaitsolution.telesoin.domain.tenant.Etablissement.inscrire(ICI, "CISSS",
                    "exploitation", MAINTENANT));
            etablissements.add(ca.vinaitsolution.telesoin.domain.tenant.Etablissement.preparer(
                    new IdentifiantEtablissement("PREPARE"), "En préparation", "exploitation", MAINTENANT));

            assertThat(reprise(ReconstituerLesTraces.ServiceDItineraires.de(itineraires), 100).pourLOrdonnanceur())
                    .isEqualTo(1);
            assertThat(traces.journal).singleElement().satisfies(journalise -> {
                assertThat(journalise.declencheur()).isEqualTo(
                        ca.vinaitsolution.telesoin.domain.route.BilanDeReprise.Declencheur.ORDONNANCEUR);
                assertThat(journalise.par()).isEqualTo("ordonnanceur");
            });
        }
    }

    @Nested
    @DisplayName("modification d'une route à la main (critère 6.2)")
    class Modification {

        @Test
        @DisplayName("une visite passe d'une route à l'autre; la version dit « Modification à la main » et son motif")
        void modifier() {
            UUID premiere = visite("12, rue des Érables");
            UUID seconde = visite("150, avenue Rouleau");
            PlanifierLesRoutes.VuePlan optimise = router.optimiser(pilote, sad, MARDI, null);
            assertThat(optimise.routes()).flatExtracting(PlanifierLesRoutes.VueRoute::etapes).hasSize(2);

            PlanifierLesRoutes.VuePlan modifie = router.modifier(pilote, sad, MARDI, "inf.b", List.of(seconde),
                    " Urgence chez Louise ");

            assertThat(modifie.version()).isEqualTo(2);
            assertThat(modifie.origine()).isEqualTo("Modification à la main");
            assertThat(routes.versions.getLast().motif()).isEqualTo("Urgence chez Louise");
            assertThat(modifie.routes()).filteredOn(route -> route.intervenant().equals("inf.b")).singleElement()
                    .satisfies(route -> assertThat(route.etapes()).extracting(PlanifierLesRoutes.VueEtape::occurrence)
                            .containsExactly(seconde.toString()));
            assertThat(modifie.routes()).flatExtracting(PlanifierLesRoutes.VueRoute::etapes)
                    .extracting(PlanifierLesRoutes.VueEtape::occurrence)
                    .containsExactlyInAnyOrder(premiere.toString(), seconde.toString());
            assertThat(router.modifier(pilote, sad, MARDI, "inf.b", List.of(seconde), "  ").version()).isEqualTo(3);
            assertThat(routes.versions.getLast().motif()).isNull();
            assertThatThrownBy(() -> router.modifier(pilote, sad, MARDI.plusDays(1), "inf.b", List.of(seconde), null))
                    .hasMessageContaining("Aucun plan de routes");
            assertThatThrownBy(() -> router.modifier(pilote, sad, MARDI, "inf.b", List.of(), null))
                    .hasMessageContaining("chacune une fois");
        }
    }

    @Nested
    @DisplayName("veille périodique de l'agenda (critère 6.7, ADR-0109)")
    class Veille {

        private final List<ca.vinaitsolution.telesoin.domain.tenant.Etablissement> etablissements = new ArrayList<>(
                List.of(ca.vinaitsolution.telesoin.domain.tenant.Etablissement.inscrire(ICI, "CISSS", "exploitation",
                        MAINTENANT)));
        private final Set<IdentifiantEtablissement> sansPlanification = new java.util.HashSet<>();
        private final AnomaliesReleveesEnMemoire relevees = new AnomaliesReleveesEnMemoire();
        private long horizon = VeillerSurLaPlanification.HORIZON_PAR_DEFAUT;
        private final ca.vinaitsolution.telesoin.application.notification.EmettreDesNotifications emettre =
                NotificationsEnMemoire.ecriture(boite).notifications();

        private VeillerSurLaPlanification veille() {
            ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements registre =
                    new ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements() {
                        @Override
                        public List<ca.vinaitsolution.telesoin.domain.tenant.Etablissement> tous() {
                            return List.copyOf(etablissements);
                        }

                        @Override
                        public Optional<ca.vinaitsolution.telesoin.domain.tenant.Etablissement> parIdentifiant(
                                IdentifiantEtablissement identifiant) {
                            return Optional.empty();
                        }

                        @Override
                        public void enregistrer(ca.vinaitsolution.telesoin.domain.tenant.Etablissement etablissement) {
                            etablissements.add(etablissement);
                        }
                    };
            return new VeillerSurLaPlanification(sources, new VeillerSurLaPlanification.Suivi(routes, relevees),
                new VeillerSurLaPlanification.Perimetre(registre,
                    systeme -> !sansPlanification.contains(systeme.etablissement()), etablissement -> horizon,
                    etablissement -> frequence), emettre);
        }

        private FrequenceDeLaVeille frequence = FrequenceDeLaVeille.QUINZE_MINUTES;

        private List<String> cles() {
            return boite.tous().stream().map(envoi -> envoi.notification().cleDIdempotence()).toList();
        }

        @Test
        @DisplayName("non assignée et chevauchement poussés une fois aux responsables; résolue, rien; nouvelle, poussée")
        void uneFoisParAnomalie() {
            UUID erables = visite("12, rue des Érables");
            UUID premiere = visite("150, avenue Rouleau");
            UUID seconde = visite("150, avenue Rouleau");
            assigner(premiere, "inf.a");
            assigner(seconde, "inf.a");

            assertThat(veille().veiller()).isEqualTo(2);

            assertThat(boite.tous()).as("seule la responsable de l'équipe, dans l'application, au texte du sujet")
                    .extracting(envoi -> envoi.notification().destinataire(), envoi -> envoi.notification().sujet(),
                            envoi -> envoi.notification().canal()).containsOnly(org.assertj.core.groups.Tuple.tuple(
                            "inf.b", SujetDeNotification.INTERVENTION_A_PLANIFIER, Canal.APPLICATION));
            assertThat(cles()).allSatisfy(cle -> assertThat(cle).startsWith("INTERVENTION_A_PLANIFIER:veille:")
                    .hasSizeLessThanOrEqualTo(200).doesNotContain(erables.toString(), seconde.toString()));
            assertThat(veille().veiller()).as("chaque anomalie ne s'annonce qu'une fois").isZero();

            var sansPersonne = sources.interventions().occurrence(pilote, erables).orElseThrow();
            assigner(erables, "inf.b");
            assertThat(veille().veiller()).as("l'anomalie résolue ne pousse rien").isZero();

            sources.interventions().enregistrer(sansPersonne);
            assertThat(veille().veiller()).as("revenue à l'identique, elle est poussée de nouveau").isEqualTo(1);
            assertThat(veille().veiller()).as("et une seule fois tant qu'elle dure").isZero();
            assigner(erables, "inf.b");
            assertThat(veille().veiller()).isZero();

            visite("12, rue des Érables");
            assertThat(veille().veiller()).as("une anomalie nouvelle est poussée").isEqualTo(1);
            assertThat(boite.tous()).hasSize(4);
        }

        @Test
        @DisplayName("une intervention que le plan du jour n'a pas placée a déjà été signalée à son calcul")
        void dejaSignaleeParLePlan() {
            UUID libre = visite("1, rue Inconnue");
            router.optimiser(pilote, sad, MARDI, null);
            int auCalcul = boite.tous().size();

            assertThat(veille().veiller()).isZero();
            assertThat(boite.tous()).hasSize(auCalcul);

            var sansPersonne = sources.interventions().occurrence(pilote, libre).orElseThrow();
            assigner(libre, "inf.a");
            assertThat(veille().veiller()).isZero();
            sources.interventions().enregistrer(sansPersonne);
            assertThat(veille().veiller()).as("revenue après le plan, elle n'a été signalée par personne").isEqualTo(1);
        }

        @Test
        @DisplayName("hors de l'horizon, établissement inactif, planification non offerte, équipe dissoute : rien")
        void perimetre() {
            visite("12, rue des Érables");

            horizon = 1;
            assertThat(veille().veiller()).as("mardi est hors d'un horizon d'un jour").isZero();
            horizon = 7;
            sansPlanification.add(ICI);
            assertThat(veille().veiller()).isZero();
            sansPlanification.clear();
            etablissements.set(0, ca.vinaitsolution.telesoin.domain.tenant.Etablissement.preparer(ICI, "CISSS",
                    "exploitation", MAINTENANT));
            assertThat(veille().veiller()).isZero();
            assertThat(boite.tous()).isEmpty();
        }

        @Test
        @DisplayName("un battement ne veille l'établissement que s'il tombe sur un multiple de sa fréquence")
        void frequenceParEtablissement() {
            Instant heure = Instant.parse("2026-11-23T15:00:00Z");
            for (FrequenceDeLaVeille chacune : FrequenceDeLaVeille.values()) {
                assertThat(chacune.estDue(heure)).as(chacune.name()).isTrue();
            }
            assertThat(FrequenceDeLaVeille.CINQ_MINUTES.estDue(heure.plusSeconds(301))).isTrue();
            assertThat(FrequenceDeLaVeille.DIX_MINUTES.estDue(heure.plusSeconds(301))).isFalse();
            assertThat(FrequenceDeLaVeille.QUINZE_MINUTES.estDue(heure.plusSeconds(15 * 60 + 2))).isTrue();
            assertThat(FrequenceDeLaVeille.TRENTE_MINUTES.estDue(heure.plusSeconds(15 * 60))).isFalse();
            assertThat(FrequenceDeLaVeille.UNE_HEURE.estDue(heure.plusSeconds(30 * 60))).isFalse();
            assertThat(new VeillerSurLaPlanification.Perimetre(null, systeme -> true, null,
                    etablissement -> FrequenceDeLaVeille.UNE_HEURE).veille(etablissements.get(0),
                    ContexteAutorisation.systeme(ICI), heure.plusSeconds(300))).isFalse();
        }

        @Test
        @DisplayName("la fréquence se lit aux paramètres du module « planification », un quart d'heure à défaut")
        void frequenceParametree() {
            ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules catalogue =
                    ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules.constituer(List.of(
                            ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule.declarer(
                                    RegleDesConflitsDeLEtablissement.MODULE, "1", Set.of(), Set.of("planification"),
                                    false).avecParametres(ca.vinaitsolution.telesoin.domain.plateforme
                                    .ChampDeConfiguration.choix(FrequenceDeLaVeille.PARAMETRE, "15",
                                            FrequenceDeLaVeille.valeurs()))));
            java.time.Clock horloge = java.time.Clock.fixed(MAINTENANT, TORONTO);
            java.util.function.Function<String, FrequenceDeLaVeille> lue = valeur -> FrequenceDeLaVeille.selon(
                    new ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement(catalogue,
                            new ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai(horloge).avec(ICI,
                                    RegleDesConflitsDeLEtablissement.MODULE, FrequenceDeLaVeille.PARAMETRE, valeur),
                            horloge)).apply(ICI);
            assertThat(lue.apply("60")).isEqualTo(FrequenceDeLaVeille.UNE_HEURE);
            assertThat(lue.apply("5")).isEqualTo(FrequenceDeLaVeille.CINQ_MINUTES);
            assertThat(FrequenceDeLaVeille.selon(new ca.vinaitsolution.telesoin.application.plateforme
                    .ParametresDEtablissement(catalogue, new ca.vinaitsolution.telesoin.application.doubles
                    .ParametresDEssai(horloge), horloge)).apply(ICI)).isEqualTo(FrequenceDeLaVeille.QUINZE_MINUTES);
        }

        @Test
        @DisplayName("l'horizon se lit aux paramètres du module « planification », sept jours à défaut")
        void horizonParametre() {
            ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules catalogue =
                    ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules.constituer(List.of(
                            ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule.declarer(
                                    RegleDesConflitsDeLEtablissement.MODULE, "1", Set.of(), Set.of("planification"),
                                    false).avecParametres(ca.vinaitsolution.telesoin.domain.plateforme
                                    .ChampDeConfiguration.entier(VeillerSurLaPlanification.PARAMETRE_HORIZON, 1, 31,
                                            VeillerSurLaPlanification.HORIZON_PAR_DEFAUT))));
            java.time.Clock horloge = java.time.Clock.fixed(MAINTENANT, TORONTO);
            ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai fixes =
                    new ca.vinaitsolution.telesoin.application.doubles.ParametresDEssai(horloge).avec(ICI,
                            RegleDesConflitsDeLEtablissement.MODULE, VeillerSurLaPlanification.PARAMETRE_HORIZON, "14");
            assertThat(VeillerSurLaPlanification.horizonSelon(new ca.vinaitsolution.telesoin.application.plateforme
                    .ParametresDEtablissement(catalogue, fixes, horloge)).apply(ICI)).isEqualTo(14L);
            assertThat(VeillerSurLaPlanification.horizonSelon(new ca.vinaitsolution.telesoin.application.plateforme
                    .ParametresDEtablissement(catalogue, new ca.vinaitsolution.telesoin.application.doubles
                    .ParametresDEssai(horloge), horloge)).apply(ICI)).isEqualTo(7L);
        }
    }
}
