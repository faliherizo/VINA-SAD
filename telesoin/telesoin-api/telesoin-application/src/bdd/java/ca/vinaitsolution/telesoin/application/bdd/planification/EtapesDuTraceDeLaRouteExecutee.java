package ca.vinaitsolution.telesoin.application.bdd.planification;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.HorairesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlanificationEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PorteesDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.RoutesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.application.horaire.CalculerLesDisponibilites;
import ca.vinaitsolution.telesoin.application.horaire.SourcesDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.SourcesDeLaPlanification;
import ca.vinaitsolution.telesoin.application.planification.SuivreLaRouteExecutee;
import ca.vinaitsolution.telesoin.application.tournee.RecueillirLaTraceExecutee;
import ca.vinaitsolution.telesoin.application.tournee.TelechargerLaTournee;
import ca.vinaitsolution.telesoin.application.tournee.VuesDeLaTournee;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.PointDeService;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.Polyligne;
import ca.vinaitsolution.telesoin.domain.route.PositionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.ReglesDeLaTraceExecutee;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import ca.vinaitsolution.telesoin.domain.route.TraceExecutee;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import ca.vinaitsolution.telesoin.domain.tournee.ListesDeSaisie;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Étapes de « Le tracé de la route exécutée, derrière un réglage éteint par défaut » (US-605, critère 6.6; ADR-0207),
 * sur les doubles en mémoire. Aujourd'hui : mardi 24 novembre 2026, 15 h à Toronto.
 */
public class EtapesDuTraceDeLaRouteExecutee {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant MAINTENANT = Instant.parse("2026-11-24T20:00:00Z");
    private static final LocalDate MARDI = LocalDate.of(2026, 11, 24);
    private static final Clock HORLOGE = Clock.fixed(MAINTENANT, TORONTO);
    private static final Coordonnees CLSC = new Coordonnees(48.4489, -68.5230);
    private static final Coordonnees ERABLES = new Coordonnees(48.4300, -68.5400);
    private static final UUID VISITE = new UUID(0x605, 1);

    private final RoutesEnMemoire.TracesExecutees traces = new RoutesEnMemoire.TracesExecutees();
    private final RoutesEnMemoire.Plans plans = new RoutesEnMemoire.Plans();
    private final Map<UUID, Intervalle> reelles = new HashMap<>();
    private ReglesDeLaTraceExecutee reglage = ReglesDeLaTraceExecutee.eteinte();
    private final RecueillirLaTraceExecutee recueillir = new RecueillirLaTraceExecutee(traces, etablissement -> HORLOGE,
            etablissement -> reglage);
    private final List<TraceExecutee.Releve> envoyees = new ArrayList<>();
    private UUID sad;
    private SourcesDeLaPlanification sources;
    private SuivreLaRouteExecutee.VueExecution execution;
    private RuntimeException refus;

    private static ContexteAutorisation intervenante(String compte, String... permissions) {
        return new ContexteAutorisation(compte, ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT), Set.of(permissions));
    }

    private static ContexteAutorisation infA() {
        return intervenante("inf.a", "terrain.saisies.synchroniser", "terrain.tournee.consulter");
    }

    private static TraceExecutee.Releve releve(LocalDate jour, int heure, int minute, double latitude,
                                               double precision) {
        return new TraceExecutee.Releve(jour.atTime(heure, minute).atZone(TORONTO).toInstant(), latitude, -68.523,
                precision);
    }

    private void envoyer(ContexteAutorisation contexte, List<TraceExecutee.Releve> lot) {
        try {
            recueillir.recueillir(contexte, lot);
            refus = null;
        } catch (RuntimeException refusDuCas) {
            refus = refusDuCas;
        }
    }

    @Etantdonné("l'établissement n'a pas réglé le tracé de la route exécutée")
    public void eteint() {
        reglage = ReglesDeLaTraceExecutee.eteinte();
    }

    @Etantdonné("l'établissement recueille le tracé de la route exécutée, gardé {int} jours")
    public void allume(int jours) {
        reglage = new ReglesDeLaTraceExecutee(true, jours, 50);
    }

    @Etantdonné("l'établissement éteint ensuite le recueil")
    public void eteintEnsuite() {
        reglage = ReglesDeLaTraceExecutee.eteinte();
    }

    @Etantdonné("le tracé de inf.b a été gardé il y a {int} jours")
    public void traceAncien(int jours) {
        LocalDate jour = MARDI.minusDays(jours);
        traces.ajouter(infA(), "inf.b", jour, List.of(new PositionDeTrace(jour.atTime(9, 0).atZone(TORONTO)
                .toInstant(), CLSC)));
    }

    @Quand("inf.a envoie une position relevée mardi à 9 h 45")
    public void unePosition() {
        envoyer(infA(), List.of(releve(MARDI, 9, 45, 48.4489, 10)));
    }

    @Quand("inf.a envoie une position relevée mardi à 9 h 45, incertaine de {int} m")
    public void incertaine(int metres) {
        envoyer(infA(), List.of(releve(MARDI, 9, 45, 48.4489, metres)));
    }

    @Quand("inf.a envoie des positions relevées mardi à 9 h 45, 9 h 46 à quelques mètres, et 10 h 10")
    public void troisPositions() {
        envoyees.addAll(List.of(releve(MARDI, 9, 45, 48.4489, 10), releve(MARDI, 9, 46, 48.44891, 12),
                releve(MARDI, 10, 10, 48.4300, 8)));
        envoyer(infA(), envoyees);
    }

    @Quand("inf.a envoie de nouveau les mêmes positions")
    public void renvoi() {
        envoyer(infA(), envoyees);
    }

    @Quand("inf.a envoie une position d'il y a {int} jours et une de mardi à 9 h 45")
    public void ancienneEtRecente(int jours) {
        envoyer(infA(), List.of(releve(MARDI.minusDays(jours), 9, 45, 48.4489, 10),
                releve(MARDI, 9, 45, 48.4489, 10)));
    }

    @Quand("une personne sans la permission de synchroniser envoie une position relevée mardi à 9 h 45")
    public void sansPermission() {
        envoyer(intervenante("inf.c"), List.of(releve(MARDI, 9, 45, 48.4489, 10)));
    }

    @Alors("l'envoi est refusé : {string}")
    public void refuse(String motif) {
        assertThat(refus).isNotNull().hasMessageContaining(motif);
    }

    @Alors("l'envoi est refusé faute de permission")
    public void accesRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("aucune position de inf.a n'est gardée mardi")
    public void aucuneMardi() {
        assertThat(traces.de(infA(), "inf.a", MARDI)).isEmpty();
    }

    @Alors("aucune position de inf.a n'est gardée il y a {int} jours")
    public void aucuneAncienne(int jours) {
        assertThat(traces.de(infA(), "inf.a", MARDI.minusDays(jours))).isEmpty();
    }

    @Alors("{int} position(s) de inf.a est/sont gardée(s) mardi(, ramenées sur la grille de 50 m)")
    public void gardees(int nombre) {
        List<PositionDeTrace> gardees = traces.de(infA(), "inf.a", MARDI);
        assertThat(gardees).hasSize(nombre);
        assertThat(gardees.getFirst().point()).isEqualTo(TraceExecutee.surLaGrille(48.4489, -68.523, 50));
    }

    @Alors("le tracé de inf.b d'il y a {int} jours est oublié")
    public void oublie(int jours) {
        assertThat(traces.de(infA(), "inf.b", MARDI.minusDays(jours))).isEmpty();
    }

    @Alors("le paquet de tournée annonce le recueil éteint")
    public void paquetEteint() {
        assertThat(paquet().traceExecutee().recueillie()).isFalse();
    }

    @Alors("le paquet de tournée annonce le recueil allumé")
    public void paquetAllume() {
        assertThat(paquet().traceExecutee()).isEqualTo(new VuesDeLaTournee.VueRecueilDeLaTrace(true, 50));
    }

    private VuesDeLaTournee.VuePaquet paquet() {
        return new TelechargerLaTournee(new TelechargerLaTournee.Lectures((contexte, du, au) -> List.of(),
                (contexte, usagers) -> Map.of(), null, contexte -> new ListesDeSaisie(null, null, null),
                (contexte, jour) -> Optional.empty()), etablissement -> HORLOGE,
                etablissement -> ReglesDeLaTournee.parDefaut(), etablissement -> reglage).telecharger(infA());
    }

    @Etantdonné("la route de mardi de inf.a passe au 12, rue des Érables")
    public void route() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        ReferentielsDEssai referentiels = new ReferentielsDEssai();
        sad = UUID.randomUUID();
        organisation.enregistrerPointDeService(new PointDeService("UNITE-1", ICI, "RIMOUSKI", "CLSC de Rimouski",
                "165, rue des Gouverneurs, Rimouski"));
        organisation.enregistrerEquipe(Equipe.constituer(new IdentifiantEquipe(sad), ICI, "UNITE-1", "Équipe SAD",
                Set.of("inf.a", "pilote")));
        AtomicLong compteur = new AtomicLong();
        SourcesDesHoraires horaires = new SourcesDesHoraires(new HorairesEnMemoire.Horaires(),
                new HorairesEnMemoire.Exceptions(), new HorairesEnMemoire.Absences(), organisation,
                new SocleOrganisationnelEnMemoire.Ports(), referentiels.consultation(), etablissement -> HORLOGE,
                () -> new UUID(0xD1, compteur.incrementAndGet()));
        sources = new SourcesDeLaPlanification(new PlanificationEnMemoire.Interventions(),
                new PlanificationEnMemoire.Competences(), organisation, referentiels.consultation(),
                etablissement -> HORLOGE, () -> new UUID(0xD2, compteur.incrementAndGet()),
                new SourcesDeLaPlanification.Controles(new CalculerLesDisponibilites(horaires),
                        (contexte, intervenant, permission) -> true, etablissement -> RegleDesConflits.parDefaut(),
                        (contexte, lesUsagers) -> Map.of()),
                new SourcesDeLaPlanification.Dossiers(new DepotsEnMemoire.Usagers(),
                        PorteesDEssai.duDossier(new DepotsEnMemoire.Consentements(), HORLOGE), aucunRattachement(),
                        (contexte, lesUsagers) -> Map.of(), (contexte, vise, jour) -> Optional.empty()));
        Instant neufHeures = MARDI.atTime(LocalTime.of(9, 0)).atZone(TORONTO).toInstant();
        PlanDeRoutes.Route laRoute = new PlanDeRoutes.Route("inf.a", List.of(new PlanDeRoutes.Etape(VISITE,
                neufHeures, neufHeures.plusSeconds(2700), 600, 2500)), 600, 2500,
                Optional.of(new TraceDeRoute(Polyligne.encoder(List.of(CLSC, ERABLES, CLSC)),
                        List.of(CLSC, ERABLES, CLSC))));
        plans.ajouter(new VersionDePlan(UUID.randomUUID(), ICI, new IdentifiantEquipe(sad), MARDI, 1,
                VersionDePlan.Origine.OPTIMISATION, "pilote", MAINTENANT.minusSeconds(86_400), null,
                new PlanDeRoutes(List.of(laRoute), List.of())));
    }

    @Etantdonné("inf.a a fait cette visite de 9 h 40 à 10 h 20")
    public void faite() {
        reelles.put(VISITE, new Intervalle(MARDI.atTime(9, 40).atZone(TORONTO).toInstant(),
                MARDI.atTime(10, 20).atZone(TORONTO).toInstant()));
    }

    @Etantdonné("inf.a a envoyé des positions relevées mardi à 9 h 30, 9 h 45, 10 h 10 et 10 h 30")
    public void positionsDuJour() {
        recueillir.recueillir(infA(), List.of(releve(MARDI, 9, 30, 48.4489, 10), releve(MARDI, 9, 45, 48.4400, 10),
                releve(MARDI, 10, 10, 48.4300, 10), releve(MARDI, 10, 30, 48.4489, 10)));
    }

    @Quand("le pilotage compare la route de mardi au réalisé")
    public void comparer() {
        ContexteAutorisation pilote = new ContexteAutorisation("pilote", ICI, Set.of(), Set.of(Role.ROLE_TS_PILOTAGE));
        execution = new SuivreLaRouteExecutee(sources, plans, (contexte, occurrences) -> reelles,
                new RoutesEnMemoire.Justifications(), etablissement -> java.time.Duration.ofMinutes(15),
                new SuivreLaRouteExecutee.TracesDesRoutes(traces, etablissement -> reglage))
                .executee(pilote, sad, MARDI);
    }

    @Alors("la route de inf.a porte son tracé planifié")
    public void tracePlanifie() {
        assertThat(Polyligne.decoder(execution.routes().getFirst().tracePlanifie())).containsExactly(CLSC, ERABLES,
                CLSC);
    }

    @Alors("son tracé exécuté compte {int} positions, de {string} à {string}")
    public void traceExecute(int positions, String premiere, String derniere) {
        SuivreLaRouteExecutee.VueTraceExecutee trace = execution.routes().getFirst().traceExecutee();
        assertThat(execution.traceRecueillie()).isTrue();
        assertThat(trace.positions()).isEqualTo(positions);
        assertThat(trace.premiere()).endsWith("T" + premiere);
        assertThat(trace.derniere()).endsWith("T" + derniere);
    }

    @Alors("la vue dit que le recueil est éteint")
    public void vueEteinte() {
        assertThat(execution.traceRecueillie()).isFalse();
    }

    @Alors("la route de inf.a ne porte aucun tracé exécuté")
    public void aucunTrace() {
        assertThat(execution.routes().getFirst().traceExecutee()).isNull();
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
}
