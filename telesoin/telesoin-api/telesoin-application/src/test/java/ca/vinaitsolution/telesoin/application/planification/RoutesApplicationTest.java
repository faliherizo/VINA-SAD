package ca.vinaitsolution.telesoin.application.planification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.HorairesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlanificationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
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
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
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
import ca.vinaitsolution.telesoin.domain.route.ProblemeDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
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
    private final RoutesEnMemoire routes = new RoutesEnMemoire();
    private final LieuxEnMemoire lieux = new LieuxEnMemoire();
    private ReferentielsDEssai referentiels;
    private PlanifierLesInterventions planifier;
    private PlanifierLesRoutes router;
    private SourcesDeLaPlanification sources;
    private final AvisEnMemoire avisEmis = new AvisEnMemoire();
    private UUID sad;
    private IdentifiantUsager louise;

    /** Plans et verrous en mémoire, fidèles au dépôt JDBC : en ajout seul, le verrou le plus récent fait foi. */
    private static final class RoutesEnMemoire implements DepotRoutes {
        final List<VersionDePlan> versions = new ArrayList<>();
        final Map<UUID, Optional<String>> verrous = new HashMap<>();

        @Override
        public void ajouter(VersionDePlan version) {
            versions.add(version);
        }

        @Override
        public Optional<VersionDePlan> derniere(ContexteAutorisation contexte, IdentifiantEquipe equipe, LocalDate jour) {
            return versions.stream().filter(v -> v.equipe().equals(equipe) && v.jour().equals(jour))
                    .max(Comparator.comparingInt(VersionDePlan::numero));
        }

        @Override
        public void verrouiller(ContexteAutorisation contexte, UUID occurrence, Optional<String> intervenant, String par,
                                Instant le) {
            verrous.put(occurrence, intervenant);
        }

        @Override
        public Map<UUID, String> verrous(ContexteAutorisation contexte, Collection<UUID> occurrences) {
            Map<UUID, String> lus = new HashMap<>();
            occurrences.forEach(occurrence -> verrous.getOrDefault(occurrence, Optional.empty())
                    .ifPresent(intervenant -> lus.put(occurrence, intervenant)));
            return lus;
        }
    }

    /** Avis d'affectation en mémoire, fidèles au dépôt JDBC : la prise de connaissance s'inscrit une fois. */
    private static final class AvisEnMemoire implements DepotAvisDAffectation {
        final List<AvisDAffectation> tous = new ArrayList<>();

        @Override
        public void ajouter(List<AvisDAffectation> avis) {
            tous.addAll(avis);
        }

        @Override
        public List<AvisDAffectation> deLIntervenant(ContexteAutorisation contexte, String intervenant,
                                                     Instant depuis) {
            return tous.stream().filter(avis -> avis.intervenant().equals(intervenant))
                    .filter(avis -> !avis.le().isBefore(depuis))
                    .sorted(Comparator.comparing(AvisDAffectation::le).reversed()).toList();
        }

        @Override
        public Optional<AvisDAffectation> avis(ContexteAutorisation contexte, UUID identifiant) {
            return tous.stream().filter(avis -> avis.identifiant().equals(identifiant)).findFirst();
        }

        @Override
        public void prendreConnaissance(ContexteAutorisation contexte, UUID identifiant, Instant le) {
            tous.replaceAll(avis -> avis.identifiant().equals(identifiant) ? avis.prendreConnaissance(le) : avis);
        }
    }

    private static final class LieuxEnMemoire implements DepotLieux {
        final Map<String, Coordonnees> retenus = new HashMap<>();

        @Override
        public Optional<Coordonnees> lieu(IdentifiantEtablissement etablissement, AdresseNormalisee adresse) {
            return Optional.ofNullable(retenus.get(adresse.valeur()));
        }

        @Override
        public void retenir(IdentifiantEtablissement etablissement, AdresseNormalisee adresse, Coordonnees coordonnees,
                            Instant le) {
            retenus.put(adresse.valeur(), coordonnees);
        }
    }

    /** Glouton : chaque intervention, par début de fenêtre, au premier intervenant compétent (ou verrouillé) libre. */
    private static PlanDeRoutes glouton(ProblemeDeRoutes probleme, MatriceDeDeplacements matrice) {
        Map<String, List<PlanDeRoutes.Etape>> etapes = new HashMap<>();
        Map<String, Instant> libres = new HashMap<>();
        probleme.ressources().forEach(ressource -> libres.put(ressource.intervenant(), ressource.debut()));
        List<PlanDeRoutes.NonAffectee> laissees = new ArrayList<>();
        for (ProblemeDeRoutes.Arret arret : probleme.arrets().stream()
                .sorted(Comparator.comparing(ProblemeDeRoutes.Arret::debut)).toList()) {
            Optional<ProblemeDeRoutes.Ressource> choisie = probleme.ressources().stream()
                    .filter(ressource -> ressource.tient(arret.competences()))
                    .filter(ressource -> arret.verrou().map(ressource.intervenant()::equals).orElse(true))
                    .filter(ressource -> !libres.get(ressource.intervenant()).isAfter(arret.fin()))
                    .findFirst();
            if (choisie.isEmpty()) {
                laissees.add(new PlanDeRoutes.NonAffectee(arret.occurrence(), probleme.raison(arret)));
                continue;
            }
            String intervenant = choisie.get().intervenant();
            Instant debut = libres.get(intervenant).isAfter(arret.debut()) ? libres.get(intervenant) : arret.debut();
            etapes.computeIfAbsent(intervenant, cle -> new ArrayList<>()).add(new PlanDeRoutes.Etape(arret.occurrence(),
                    debut, debut.plus(arret.duree()), 600, 2500));
            libres.put(intervenant, debut.plus(arret.duree()));
        }
        return new PlanDeRoutes(etapes.entrySet().stream().map(entree -> new PlanDeRoutes.Route(entree.getKey(),
                entree.getValue(), 600, 2500)).toList(), laissees);
    }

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
        PlanificationEnMemoire.Competences competences = new PlanificationEnMemoire.Competences();
        PorteeDAccesAuDossier portee = new PorteeDAccesAuDossier() {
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
                competences, organisation, referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                () -> new UUID(0xE2, compteur.incrementAndGet()),
                new SourcesDeLaPlanification.Controles(new CalculerLesDisponibilites(horaires),
                        (contexte, intervenant, permission) -> true, etab -> RegleDesConflits.parDefaut(),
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
                }, (contexte, lesUsagers) -> Map.of()));
        planifier = new PlanifierLesInterventions(sources);
        router = new PlanifierLesRoutes(sources, new PlanifierLesRoutes.Moteurs(adresse -> {
            geocodees.add(adresse);
            return Optional.ofNullable(ADRESSES.get(new AdresseNormalisee(adresse).valeur()));
        }, points -> {
            long[][] valeurs = new long[points.size()][points.size()];
            return new MatriceDeDeplacements(valeurs, valeurs);
        }, RoutesApplicationTest::glouton), new PlanifierLesRoutes.Registres(lieux, routes,
                new SocleOrganisationnelEnMemoire.Ports()));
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
        assertThat(plan.routes().getFirst().departLatitude()).isEqualTo(48.4489);
        assertThat(plan.nonAffectees()).extracting(PlanifierLesRoutes.VueNonAffectee::occurrence,
                PlanifierLesRoutes.VueNonAffectee::raison).containsExactlyInAnyOrder(
                org.assertj.core.groups.Tuple.tuple(inconnue.toString(), "LIEU_INTROUVABLE"),
                org.assertj.core.groups.Tuple.tuple(specialisee.toString(), "AUCUN_INTERVENANT_COMPETENT"));

        int appels = geocodees.size();
        router.optimiser(pilote, sad, MARDI, null);
        assertThat(geocodees).as("seule l'adresse introuvable est redemandée").hasSize(appels + 1);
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
            return new AppliquerLePlanDeRoutes(sources, routes, avisEmis,
                    new ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire.Transaction()).appliquer(pilote, sad,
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
                    new ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire.Transaction());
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
        @DisplayName("une intervenante n'applique pas un plan")
        void permission() {
            assertThatThrownBy(() -> new AppliquerLePlanDeRoutes(sources, routes, avisEmis,
                    new ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire.Transaction()).appliquer(infA, sad,
                    new AppliquerLePlanDeRoutes.CommandeApplication(MARDI, motif("AUTRE"), null, null)))
                    .isInstanceOf(ca.vinaitsolution.telesoin.domain.partage.AccesRefuse.class);
        }
    }
}
