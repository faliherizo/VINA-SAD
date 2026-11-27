package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce que la reprise des tracés a fait d'une route sans tracé (critère 6.3, ADR-0144), consigné une fois pour toutes :
 * son tracé reconstitué, ou la raison pour laquelle il n'a pu l'être. Seule la géométrie s'ajoute : la route
 * planifiée — sa séquence, ses heures, ses trajets — ne change pas.
 */
public record ReconstitutionDeTrace(UUID version, String intervenant, Issue issue, Optional<TraceDeRoute> trace,
                                    Instant le) {

    /** L'issue d'une route reprise. */
    public enum Issue {
        /** Le moteur a tracé la route : la carte la dessine par les rues. */
        RECONSTITUE,
        /** Le réseau routier ne relie pas ses points de passage : la carte la relie en segments. */
        SANS_CHEMIN,
        /** Un point de passage — départ ou visite — n'est plus localisable : aucun tracé ne s'invente. */
        LIEUX_INCONNUS
    }

    public ReconstitutionDeTrace {
        if (version == null || intervenant == null || intervenant.isBlank() || issue == null || le == null) {
            throw new RegleMetierViolee("refus.domaine.route.reconstitution-porte-sa-route",
                    "Une reconstitution de tracé porte sa version, son intervenant, son issue et son instant.");
        }
        trace = trace == null ? Optional.empty() : trace;
        if (trace.isPresent() != (issue == Issue.RECONSTITUE)) {
            throw new RegleMetierViolee("refus.domaine.route.trace-reconstitue-seulement-si-reconstitue",
                    "Seule une route reconstituée porte un tracé, et elle en porte un.");
        }
    }

    /** La route, tracée à cet instant. */
    public static ReconstitutionDeTrace reconstituee(RouteSansTrace route, TraceDeRoute trace, Instant le) {
        return new ReconstitutionDeTrace(route.version(), route.intervenant(), Issue.RECONSTITUE,
                Optional.ofNullable(trace).map(calcule -> calcule.reconstitueLe(le)), le);
    }

    /** La route, restée sans tracé pour cette raison. */
    public static ReconstitutionDeTrace sansTrace(RouteSansTrace route, Issue raison, Instant le) {
        return new ReconstitutionDeTrace(route.version(), route.intervenant(), raison, Optional.empty(), le);
    }
}
