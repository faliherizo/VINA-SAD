package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.route.AdresseNormalisee;
import ca.vinaitsolution.telesoin.domain.route.AvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.route.DepotAvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.DepotJustificationsDEcart;
import ca.vinaitsolution.telesoin.domain.route.DepotLieux;
import ca.vinaitsolution.telesoin.domain.route.BilanDeReprise;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesExecutees;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesReconstituees;
import ca.vinaitsolution.telesoin.domain.route.PositionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.ReconstitutionDeTrace;
import ca.vinaitsolution.telesoin.domain.route.RouteSansTrace;
import ca.vinaitsolution.telesoin.domain.route.TailleDeLot;
import ca.vinaitsolution.telesoin.domain.route.JustificationDEcart;
import ca.vinaitsolution.telesoin.domain.route.MatriceDeDeplacements;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.Polyligne;
import ca.vinaitsolution.telesoin.domain.route.ProblemeDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.TraceDeRoute;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Doubles en mémoire des routes (ADR-0062, ADR-0069) : plans et verrous, lieux géocodés, avis d'affectation, et un
 * optimiseur glouton déterministe. Partagés par les essais unitaires et les scénarios BDD de l'application.
 */
public final class RoutesEnMemoire {

    private RoutesEnMemoire() {
    }

    /** Plans et verrous en mémoire, fidèles au dépôt JDBC : en ajout seul, le verrou le plus récent fait foi. */
    public static final class Plans implements DepotRoutes {
        public final List<VersionDePlan> versions = new ArrayList<>();
        public final Map<UUID, Optional<String>> verrous = new HashMap<>();
        /** Les tracés reconstitués après coup (ADR-0144), par « version/intervenant » : lus à côté de la version. */
        public final Map<String, TraceDeRoute> reconstitues = new HashMap<>();

        @Override
        public void ajouter(VersionDePlan version) {
            versions.add(version);
        }

        @Override
        public Optional<VersionDePlan> derniere(ContexteAutorisation contexte, IdentifiantEquipe equipe, LocalDate jour) {
            return versions.stream().filter(v -> v.equipe().equals(equipe) && v.jour().equals(jour))
                    .max(Comparator.comparingInt(VersionDePlan::numero)).map(this::avecLesReconstitues);
        }

        /** Comme le dépôt JDBC : le tracé gardé avec la version, à défaut celui reconstitué. */
        private VersionDePlan avecLesReconstitues(VersionDePlan version) {
            List<PlanDeRoutes.Route> routes = version.plan().routes().stream().map(route -> route.trace().isPresent()
                    ? route : Optional.ofNullable(reconstitues.get(version.identifiant() + "/" + route.intervenant()))
                    .map(route::avecTrace).orElse(route)).toList();
            return new VersionDePlan(version.identifiant(), version.etablissement(), version.equipe(), version.jour(),
                    version.numero(), version.origine(), version.par(), version.le(), version.motif(),
                    new PlanDeRoutes(routes, version.plan().nonAffectees()));
        }

        @Override
        public Optional<PlanDeRoutes.Route> routeDe(ContexteAutorisation contexte, String intervenant, LocalDate jour) {
            return versions.stream().filter(version -> version.jour().equals(jour))
                    .filter(version -> derniere(contexte, version.equipe(), jour).orElseThrow().numero() == version.numero())
                    .sorted(Comparator.comparing(VersionDePlan::le).reversed())
                    .flatMap(version -> version.plan().routes().stream())
                    .filter(route -> route.intervenant().equals(intervenant)).findFirst();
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

    /**
     * Tracés reconstitués et journal de la reprise en mémoire (ADR-0144), fidèles au dépôt JDBC : les routes sans
     * tracé jamais reprises, des plus anciennes aux plus récentes; une route ne se consigne qu'une fois.
     */
    public static final class Traces implements DepotTracesReconstituees {
        private final Plans plans;
        public final List<ReconstitutionDeTrace> consignees = new ArrayList<>();
        public final List<BilanDeReprise> journal = new ArrayList<>();

        public Traces(Plans plans) {
            this.plans = plans;
        }

        @Override
        public List<RouteSansTrace> sansTrace(ContexteAutorisation contexte, TailleDeLot lot) {
            return plans.versions.stream().filter(version -> version.etablissement().equals(contexte.etablissement()))
                    .sorted(Comparator.comparing(VersionDePlan::jour).thenComparing(VersionDePlan::le))
                    .flatMap(version -> version.plan().routes().stream().filter(route -> route.trace().isEmpty())
                            .filter(route -> !consignee(version.identifiant(), route.intervenant()))
                            .map(route -> new RouteSansTrace(version.identifiant(), version.equipe(), version.jour(),
                                    route)))
                    .limit(lot.valeur()).toList();
        }

        @Override
        public boolean consigner(ContexteAutorisation contexte, ReconstitutionDeTrace reconstitution) {
            if (consignee(reconstitution.version(), reconstitution.intervenant())) {
                return false;
            }
            consignees.add(reconstitution);
            reconstitution.trace().ifPresent(trace -> plans.reconstitues.put(reconstitution.version() + "/"
                    + reconstitution.intervenant(), trace));
            return true;
        }

        @Override
        public void journaliser(BilanDeReprise bilan) {
            journal.add(bilan);
        }

        private boolean consignee(UUID version, String intervenant) {
            return consignees.stream().anyMatch(une -> une.version().equals(version)
                    && une.intervenant().equals(intervenant));
        }
    }

    /** Avis d'affectation en mémoire, fidèles au dépôt JDBC : la prise de connaissance s'inscrit une fois. */
    public static final class Avis implements DepotAvisDAffectation {
        public final List<AvisDAffectation> tous = new ArrayList<>();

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

    /** Lieux géocodés en mémoire, retenus par adresse normalisée. */
    public static final class Lieux implements DepotLieux {
        public final Map<String, Coordonnees> retenus = new HashMap<>();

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
    public static PlanDeRoutes glouton(ProblemeDeRoutes probleme, MatriceDeDeplacements matrice) {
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

    /**
     * Moteur d'itinéraires à vol d'oiseau (ADR-0104) : la matrice suit la distance du grand cercle à 50 km/h, et le
     * tracé relie les points de passage en segments droits. Il tient le même contrat qu'OSRM
     * ({@code ContratDuMoteurDItineraires}), sans réseau routier.
     */
    public static final class Itineraires implements MatriceDeDeplacements.Calcul, TraceDeRoute.Calcul {
        private static final double RAYON_TERRESTRE_METRES = 6_371_008.8;
        private static final double METRES_PAR_SECONDE = 50_000 / 3600.0;
        public final List<List<Coordonnees>> tracesDemandes = new ArrayList<>();

        @Override
        public MatriceDeDeplacements entre(List<Coordonnees> points) {
            long[][] durees = new long[points.size()][points.size()];
            long[][] distances = new long[points.size()][points.size()];
            for (int de = 0; de < points.size(); de++) {
                for (int vers = 0; vers < points.size(); vers++) {
                    double metres = aVolDOiseau(points.get(de), points.get(vers));
                    distances[de][vers] = Math.round(metres);
                    durees[de][vers] = Math.round(metres / METRES_PAR_SECONDE);
                }
            }
            return new MatriceDeDeplacements(durees, distances);
        }

        @Override
        public Optional<TraceDeRoute> par(List<Coordonnees> passages) {
            TraceDeRoute.exigerDesPassages(passages);
            tracesDemandes.add(List.copyOf(passages));
            return Optional.of(new TraceDeRoute(Polyligne.encoder(passages), passages));
        }

        /** Distance du grand cercle, en mètres (formule de haversine). */
        public static double aVolDOiseau(Coordonnees de, Coordonnees vers) {
            double phi1 = Math.toRadians(de.latitude());
            double phi2 = Math.toRadians(vers.latitude());
            double dPhi = phi2 - phi1;
            double dLambda = Math.toRadians(vers.longitude() - de.longitude());
            double a = Math.pow(Math.sin(dPhi / 2), 2)
                    + Math.cos(phi1) * Math.cos(phi2) * Math.pow(Math.sin(dLambda / 2), 2);
            return 2 * RAYON_TERRESTRE_METRES * Math.asin(Math.sqrt(a));
        }
    }

    /** Justifications d'écart en mémoire, fidèles au dépôt JDBC : en ajout seul, la plus récente fait foi. */
    public static final class Justifications implements DepotJustificationsDEcart {
        public final List<JustificationDEcart> toutes = new ArrayList<>();

        @Override
        public void ajouter(JustificationDEcart justification) {
            toutes.add(justification);
        }

        @Override
        public Map<UUID, JustificationDEcart> desOccurrences(ContexteAutorisation contexte,
                                                            Collection<UUID> occurrences) {
            Map<UUID, JustificationDEcart> lues = new HashMap<>();
            toutes.stream().filter(une -> occurrences.contains(une.occurrence()))
                    .forEach(une -> lues.put(une.occurrence(), une));
            return lues;
        }
    }

    /**
     * Les tracés des routes exécutées (ADR-0207), par établissement, intervenant et jour; un instant déjà reçu ne
     * s'ajoute pas deux fois, comme en base.
     */
    public static final class TracesExecutees implements DepotTracesExecutees {

        private record Cle(String etablissement, String intervenant, LocalDate jour) {
        }

        private final Map<Cle, TreeMap<Instant, PositionDeTrace>> traces = new HashMap<>();

        private static Cle cle(ContexteAutorisation contexte, String intervenant, LocalDate jour) {
            return new Cle(contexte.etablissement().code(), intervenant, jour);
        }

        @Override
        public int ajouter(ContexteAutorisation contexte, String intervenant, LocalDate jour,
                           List<PositionDeTrace> positions) {
            TreeMap<Instant, PositionDeTrace> trace = traces.computeIfAbsent(cle(contexte, intervenant, jour),
                    nouvelle -> new TreeMap<>());
            int avant = trace.size();
            positions.forEach(position -> trace.putIfAbsent(position.releveeA(), position));
            return trace.size() - avant;
        }

        @Override
        public List<PositionDeTrace> de(ContexteAutorisation contexte, String intervenant, LocalDate jour) {
            return List.copyOf(traces.getOrDefault(cle(contexte, intervenant, jour), new TreeMap<>()).values());
        }

        @Override
        public int oublierAvant(ContexteAutorisation contexte, LocalDate premierJourConserve) {
            List<Cle> oubliees = traces.keySet().stream()
                    .filter(cle -> cle.etablissement().equals(contexte.etablissement().code())
                            && cle.jour().isBefore(premierJourConserve)).toList();
            return oubliees.stream().mapToInt(cle -> traces.remove(cle).size()).sum();
        }
    }
}
