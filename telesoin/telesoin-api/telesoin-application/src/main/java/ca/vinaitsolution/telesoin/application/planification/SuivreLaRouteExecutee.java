package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.usager.ParametresAuLieu;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.planification.InterventionPlanifiee;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.route.DepotJustificationsDEcart;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.ExecutionDesVisites;
import ca.vinaitsolution.telesoin.domain.route.JustificationDEcart;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesExecutees;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.PositionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.ReglesDeLaTraceExecutee;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import ca.vinaitsolution.telesoin.domain.route.TraceExecutee;
import ca.vinaitsolution.telesoin.domain.route.RouteExecutee;
import ca.vinaitsolution.telesoin.domain.route.RouteExecutee.EtapeExecutee;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Suivre la route exécutée d'une équipe (critère 6.6 du Devis, ADR-0070) : la dernière version du plan de routes du
 * jour, comparée aux visites réellement faites — lues par le port {@link ExecutionDesVisites} —, et les motifs
 * des écarts, consignés en ajout seul. Le pilotage justifie un écart; il ne réécrit ni le plan ni le réalisé.
 */
public class SuivreLaRouteExecutee {

    /** Paramètre du module « planification » : l'écart d'arrivée, en minutes, tenu pour « à l'heure ». */
    public static final String PARAMETRE_TOLERANCE = "routeToleranceDEcartMinutes";

    /** Tolérance par défaut, si l'établissement n'en a pas fixé. */
    public static final long TOLERANCE_PAR_DEFAUT = 15;

    private final AccesALaPlanification acces;
    private final DepotRoutes routes;
    private final ExecutionDesVisites executions;
    private final DepotJustificationsDEcart justifications;
    private final ToleranceDEcartDeRoute tolerance;
    private final TracesDesRoutes traces;

    /**
     * Le tracé de la route exécutée (ADR-0207) : les positions gardées, et le réglage de l'établissement — éteint, rien
     * n'est lu.
     */
    public record TracesDesRoutes(DepotTracesExecutees depot,
                                  Function<IdentifiantEtablissement, ReglesDeLaTraceExecutee> regles) {

        /** Aucun tracé recueilli, quel que soit l'établissement. */
        public static TracesDesRoutes aucune() {
            return new TracesDesRoutes(null, etablissement -> ReglesDeLaTraceExecutee.eteinte());
        }
    }

    /**
     * @param tolerance l'écart d'arrivée que l'établissement tient pour « à l'heure » (paramètre du module
     *                  « planification »)
     */
    public SuivreLaRouteExecutee(SourcesDeLaPlanification sources, DepotRoutes routes, ExecutionDesVisites executions,
                                 DepotJustificationsDEcart justifications,
                                 Function<IdentifiantEtablissement, Duration> tolerance) {
        this(sources, routes, executions, justifications, tolerance, TracesDesRoutes.aucune());
    }

    /** @param traces le tracé des routes exécutées et son réglage (ADR-0207) */
    public SuivreLaRouteExecutee(SourcesDeLaPlanification sources, DepotRoutes routes, ExecutionDesVisites executions,
                                 DepotJustificationsDEcart justifications,
                                 Function<IdentifiantEtablissement, Duration> tolerance, TracesDesRoutes traces) {
        this(sources, routes, executions, justifications, ToleranceDEcartDeRoute.partout(tolerance), traces);
    }

    /**
     * @param tolerance l'écart d'arrivée tenu pour « à l'heure », au lieu de l'équipe (US-613, ADR-0214)
     * @param traces    le tracé des routes exécutées et son réglage (ADR-0207)
     */
    public SuivreLaRouteExecutee(SourcesDeLaPlanification sources, DepotRoutes routes, ExecutionDesVisites executions,
                                 DepotJustificationsDEcart justifications, ToleranceDEcartDeRoute tolerance,
                                 TracesDesRoutes traces) {
        this.acces = new AccesALaPlanification(sources);
        this.routes = routes;
        this.executions = executions;
        this.justifications = justifications;
        this.tolerance = tolerance;
        this.traces = traces;
    }

    /** La tolérance de chaque établissement, lue dans les paramètres en vigueur du module « planification ». */
    public static Function<IdentifiantEtablissement, Duration> toleranceSelon(ParametresDEtablissement parametres) {
        return etablissement -> tolerance(parametres.enVigueur(etablissement, RegleDesConflitsDeLEtablissement.MODULE));
    }

    /** La tolérance au lieu de chaque équipe : son unité, puis son territoire, puis l'établissement (US-613). */
    public static ToleranceDEcartDeRoute toleranceDesLieux(ParametresAuLieu lieux) {
        return (contexte, equipe) -> tolerance(lieux.deLEquipe(contexte, RegleDesConflitsDeLEtablissement.MODULE,
                equipe));
    }

    private static Duration tolerance(ConfigurationDeModule configuration) {
        return Duration.ofMinutes(configuration.valeur(PARAMETRE_TOLERANCE).map(Long::parseLong)
                .orElse(TOLERANCE_PAR_DEFAUT));
    }

    /** Le motif d'un écart (référentiel « motif-d-ecart-de-route ») et sa précision, pour une visite du plan du jour. */
    public record CommandeJustification(LocalDate jour, UUID occurrence, UUID motif, String precision) {
    }

    public record VueJustification(String motif, String precision, String par, String le) {
    }

    /** Une étape, prévue et réelle; les heures sont locales à l'établissement, {@code null} si non constatées. */
    public record VueEtapeExecutee(String occurrence, String lieu, int rangPrevu, String arriveePrevue,
                                   String departPrevu, String arriveeReelle, String departReel, Integer rangReel,
                                   String ponctualite, String enClair, long ecartMinutes, boolean horsSequence,
                                   boolean aJustifier, VueJustification justification) {
    }

    /**
     * Le tracé de la route exécutée (ADR-0207) : les positions relevées pendant la tournée, en polyligne encodée
     * (précision 5), et l'heure locale de la première et de la dernière.
     */
    public record VueTraceExecutee(String polyligne, int positions, String premiere, String derniere) {
    }

    /**
     * @param tracePlanifie le tracé de la route planifiée, en polyligne encodée; {@code null} si la route n'en a pas
     * @param traceExecutee le tracé de la route exécutée; {@code null} si rien n'a été relevé pendant la tournée, ou si
     *                      l'établissement ne le recueille pas
     */
    public record VueRouteExecutee(String intervenant, List<VueEtapeExecutee> etapes, long ecartsNonJustifies,
                                   String tracePlanifie, VueTraceExecutee traceExecutee) {
    }

    /** @param traceRecueillie vrai si l'établissement recueille le tracé de la route exécutée (ADR-0207) */
    public record VueExecution(int version, String jour, long toleranceMinutes, boolean traceRecueillie,
                               List<VueRouteExecutee> routes) {
    }

    @Journalise(ActeJournalise.CONSULTER_LA_ROUTE_EXECUTEE)
    public VueExecution executee(ContexteAutorisation contexte, UUID equipe, LocalDate jour) {
        return vue(contexte, plan(contexte, equipe, jour));
    }

    @Journalise(ActeJournalise.JUSTIFIER_UN_ECART_DE_ROUTE)
    public VueExecution justifier(ContexteAutorisation contexte, UUID equipe, CommandeJustification commande) {
        if (commande == null) {
            throw new RegleMetierViolee("refus.application.planification.choisissez-jour-visite-motif-ecart",
                    "Choisissez le jour, la visite et le motif de l'écart.");
        }
        VersionDePlan version = plan(contexte, equipe, commande.jour());
        EtapeExecutee etape = comparer(contexte, version).stream()
                .filter(une -> une.occurrence().equals(commande.occurrence())).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.planification.visite-plan-routes-jour",
                        "Cette visite n'est pas sur le plan de routes du jour."));
        if (!etape.aJustifier()) {
            throw new RegleMetierViolee("refus.application.planification.visite-deroulee-comme-prevu-aucun-ecart",
                    "Cette visite s'est déroulée comme prévu : aucun écart à justifier.");
        }
        ValeurDeReferentiel motif = acces.sources().referentiels().exigerActive(contexte.etablissement(),
                ReferentielsDeLaPlanification.MOTIF_D_ECART_DE_ROUTE, commande.motif());
        justifications.ajouter(new JustificationDEcart(acces.sources().identifiants().get(), contexte.etablissement(),
                etape.occurrence(), motif.id(), commande.precision(), contexte.identifiantUtilisateur(),
                acces.horloge(contexte).instant()));
        return vue(contexte, version);
    }

    private VersionDePlan plan(ContexteAutorisation contexte, UUID equipe, LocalDate jour) {
        AccesALaPlanification.exigerLaPlanification(contexte);
        if (jour == null) {
            throw new RegleMetierViolee("refus.application.planification.choisissez-jour-route",
                    "Choisissez le jour de la route.");
        }
        Equipe lue = acces.equipe(contexte, equipe, AccesALaPlanification.PLANIFIER);
        return routes.derniere(contexte, lue.identifiant(), jour)
                .orElseThrow(() -> new RegleMetierViolee("refus.application.planification.aucun-plan-routes-jour-route-executee-compare",
                        "Aucun plan de routes pour ce jour : la route exécutée se "
                        + "compare à un plan."));
    }

    private List<EtapeExecutee> comparer(ContexteAutorisation contexte, VersionDePlan version) {
        Map<UUID, Intervalle> reelles = executions.de(contexte, occurrences(version.plan()));
        Duration permise = tolerance.pour(contexte, version.equipe());
        return version.plan().routes().stream()
                .flatMap(route -> RouteExecutee.comparer(route, reelles, permise).stream()).toList();
    }

    private VueExecution vue(ContexteAutorisation contexte, VersionDePlan version) {
        Set<UUID> occurrences = occurrences(version.plan());
        Map<UUID, Intervalle> reelles = executions.de(contexte, occurrences);
        Map<UUID, JustificationDEcart> justifiees = justifications.desOccurrences(contexte, occurrences);
        Map<UUID, String> lieux = lieux(contexte, occurrences);
        Referentiel motifs = acces.sources().referentiels().referentiel(contexte.etablissement(),
                ReferentielsDeLaPlanification.MOTIF_D_ECART_DE_ROUTE);
        Duration permise = tolerance.pour(contexte, version.equipe());
        ZoneId fuseau = acces.fuseau(contexte);
        ReglesDeLaTraceExecutee reglage = traces.regles().apply(contexte.etablissement());
        // Éteint, rien n'est lu; un jour au-delà de la conservation n'a plus de tracé à montrer.
        boolean lisible = reglage.recueillie() && reglage.conserve(version.jour(), acces.aujourdHui(contexte));
        List<VueRouteExecutee> vues = version.plan().routes().stream().map(route -> {
            List<VueEtapeExecutee> etapes = RouteExecutee.comparer(route, reelles, permise).stream()
                    .map(etape -> vue(etape, lieux.get(etape.occurrence()), justifiees.get(etape.occurrence()),
                            motifs, fuseau)).toList();
            return new VueRouteExecutee(route.intervenant(), etapes, etapes.stream()
                    .filter(etape -> etape.aJustifier() && etape.justification() == null).count(),
                    route.trace().map(TraceDeRoute::polyligne).orElse(null),
                    lisible ? traceExecutee(contexte, version.jour(), route, reelles, fuseau) : null);
        }).toList();
        return new VueExecution(version.numero(), version.jour().toString(), permise.toMinutes(),
                reglage.recueillie(), vues);
    }

    /**
     * Les positions de l'intervenant relevées pendant sa tournée : entre le début de sa première visite faite et la fin
     * de sa dernière. Sans visite faite, il n'y a pas de tournée à tracer.
     */
    private VueTraceExecutee traceExecutee(ContexteAutorisation contexte, LocalDate jour, PlanDeRoutes.Route route,
                                           Map<UUID, Intervalle> reelles, ZoneId fuseau) {
        List<Intervalle> faites = route.etapes().stream().map(PlanDeRoutes.Etape::occurrence)
                .filter(reelles::containsKey).map(reelles::get).toList();
        List<PositionDeTrace> pendant = TraceExecutee.pendant(traces.depot().de(contexte, route.intervenant(), jour),
                TraceExecutee.tournee(faites));
        if (pendant.isEmpty()) {
            return null;
        }
        return new VueTraceExecutee(TraceExecutee.encoder(pendant), pendant.size(),
                local(pendant.getFirst().releveeA(), fuseau), local(pendant.getLast().releveeA(), fuseau));
    }

    private static VueEtapeExecutee vue(EtapeExecutee etape, String lieu, JustificationDEcart justification,
                                        Referentiel motifs, ZoneId fuseau) {
        return new VueEtapeExecutee(etape.occurrence().toString(), lieu, etape.rangPrevu(),
                local(etape.arriveePrevue(), fuseau), local(etape.departPrevu(), fuseau),
                etape.reelle().map(reelle -> local(reelle.debut(), fuseau)).orElse(null),
                etape.reelle().map(reelle -> local(reelle.fin(), fuseau)).orElse(null), etape.rangReel().orElse(null),
                etape.ponctualite().name(), etape.ponctualite().enClair(), etape.ecartMinutes(), etape.horsSequence(),
                etape.aJustifier(), justification == null ? null : new VueJustification(
                        motifs.valeur(justification.motif()).libelles().francais(), justification.precision(),
                        justification.par(), local(justification.le(), fuseau)));
    }

    private static String local(Instant instant, ZoneId fuseau) {
        return instant.atZone(fuseau).toLocalDateTime().toString();
    }

    private static Set<UUID> occurrences(PlanDeRoutes plan) {
        return plan.routes().stream().flatMap(route -> route.etapes().stream()).map(PlanDeRoutes.Etape::occurrence)
                .collect(Collectors.toSet());
    }

    /** Le lieu de chaque visite du plan qui existe encore. */
    private Map<UUID, String> lieux(ContexteAutorisation contexte, Set<UUID> occurrences) {
        List<OccurrenceDIntervention> trouvees = occurrences.stream()
                .flatMap(occurrence -> acces.sources().interventions().occurrence(contexte, occurrence).stream())
                .toList();
        Map<UUID, InterventionPlanifiee> interventions = acces.sources().interventions().interventions(contexte,
                trouvees.stream().map(OccurrenceDIntervention::intervention).collect(Collectors.toSet()));
        Map<UUID, String> lieux = new java.util.HashMap<>();
        trouvees.stream().filter(occurrence -> interventions.containsKey(occurrence.intervention()))
                .forEach(occurrence -> lieux.put(occurrence.identifiant(),
                        interventions.get(occurrence.intervention()).caracteristiques().lieu()));
        return lieux;
    }
}
