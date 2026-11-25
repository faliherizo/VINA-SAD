package ca.vinaitsolution.telesoin.domain.route;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce que l'optimiseur propose (critères 6.1, 6.3, 6.7; ADR-0062) : une route par intervenant — la séquence des
 * interventions, l'heure d'arrivée et de départ prévues, le trajet depuis l'étape précédente —, et les interventions
 * qu'aucune route n'a pu accueillir, avec leur raison.
 */
public record PlanDeRoutes(List<Route> routes, List<NonAffectee> nonAffectees) {

    public PlanDeRoutes {
        routes = List.copyOf(routes);
        nonAffectees = List.copyOf(nonAffectees);
    }

    /** Une étape de route : l'intervention, l'arrivée et le départ prévus, le trajet qui y mène. */
    public record Etape(UUID occurrence, Instant arrivee, Instant depart, long trajetSecondes, long distanceMetres) {
    }

    /**
     * La route d'un intervenant, son retour au point d'arrivée, et son tracé sur le réseau routier s'il a été calculé
     * (ADR-0104) : un plan antérieur au tracé, ou que le moteur n'a pu relier, n'en a pas.
     */
    public record Route(String intervenant, List<Etape> etapes, long retourSecondes, long retourMetres,
                        Optional<TraceDeRoute> trace) {

        public Route {
            etapes = List.copyOf(etapes);
            trace = trace == null ? Optional.empty() : trace;
        }

        /** Une route encore sans tracé, telle que l'optimiseur la propose. */
        public Route(String intervenant, List<Etape> etapes, long retourSecondes, long retourMetres) {
            this(intervenant, etapes, retourSecondes, retourMetres, Optional.empty());
        }

        /** La même route, avec son tracé. */
        public Route avecTrace(TraceDeRoute calcule) {
            return new Route(intervenant, etapes, retourSecondes, retourMetres, Optional.of(calcule));
        }

        public long distanceTotale() {
            return etapes.stream().mapToLong(Etape::distanceMetres).sum() + retourMetres;
        }

        public long trajetTotal() {
            return etapes.stream().mapToLong(Etape::trajetSecondes).sum() + retourSecondes;
        }
    }

    /** Une intervention restée hors des routes, et pourquoi. */
    public record NonAffectee(UUID occurrence, RaisonDeNonAffectation raison) {
    }

    /** Port de l'optimiseur de routes (VRPTW) : le plan d'un problème, sur cette matrice. */
    public interface Optimiseur {
        PlanDeRoutes optimiser(ProblemeDeRoutes probleme, MatriceDeDeplacements matrice);
    }
}
