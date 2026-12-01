package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Le tracé d'une route sur le réseau routier (critères 6.3, 6.4, 6.6; ADR-0104) : la géométrie que le moteur
 * d'itinéraires a suivie, en polyligne encodée, et les points de passage qu'on lui a demandé de relier — le départ, les
 * visites dans l'ordre de la route, le retour. Il est conservé avec la version du plan : la carte dessine le chemin
 * réellement planifié, et non des segments droits.
 *
 * <p>Un plan antérieur au tracé reçoit le sien après coup, par la reprise des tracés (ADR-0144) : {@code reconstitution}
 * porte alors l'instant où il a été calculé, pour que l'écran le dise; il est vide pour un tracé calculé à la
 * planification.
 */
public record TraceDeRoute(String polyligne, List<Coordonnees> passages, Optional<Instant> reconstitution) {

    /** Port du moteur d'itinéraires : le chemin qui relie ces points, dans cet ordre. */
    @FunctionalInterface
    public interface Calcul {
        /**
         * Le tracé par ces points de passage (au moins deux); aucun si le réseau ne les relie pas. Un moteur qui ne
         * répond pas lève {@link IllegalStateException}, comme pour la matrice.
         */
        Optional<TraceDeRoute> par(List<Coordonnees> passages);
    }

    public TraceDeRoute {
        if (polyligne == null || polyligne.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.route.trace-route-porte-geometrie",
                    "Un tracé de route porte sa géométrie.");
        }
        exigerDesPassages(passages);
        if (Polyligne.decoder(polyligne).size() < 2) {
            throw new RegleMetierViolee("refus.domaine.route.geometrie-trace-compte-moins-deux-points",
                    "La géométrie d'un tracé compte au moins deux points.");
        }
        passages = List.copyOf(passages);
        reconstitution = reconstitution == null ? Optional.empty() : reconstitution;
    }

    /** Un tracé calculé à la planification. */
    public TraceDeRoute(String polyligne, List<Coordonnees> passages) {
        this(polyligne, passages, Optional.empty());
    }

    /** Le même tracé, reconstitué après coup à cet instant (ADR-0144). */
    public TraceDeRoute reconstitueLe(Instant le) {
        if (le == null) {
            throw new RegleMetierViolee("refus.domaine.route.trace-reconstitue-porte-son-instant",
                    "Un tracé reconstitué porte l'instant de sa reconstitution.");
        }
        return new TraceDeRoute(polyligne, passages, Optional.of(le));
    }

    /** Exige au moins deux points de passage : un tracé relie un départ à une arrivée. */
    public static void exigerDesPassages(List<Coordonnees> passages) {
        if (passages == null || passages.size() < 2) {
            throw new RegleMetierViolee("refus.domaine.route.trace-route-relie-moins-deux-points-passage",
                    "Un tracé de route relie au moins deux points de passage.");
        }
    }

    /** Les points de la géométrie, dans l'ordre du chemin. */
    public List<Coordonnees> points() {
        return Polyligne.decoder(polyligne);
    }

    /** Les points de passage, encodés comme la géométrie : c'est ainsi qu'ils se rangent. */
    public String passagesEncodes() {
        return Polyligne.encoder(passages);
    }

    /** Le tracé relu de sa forme rangée. */
    public static TraceDeRoute relu(String polyligne, String passagesEncodes) {
        return new TraceDeRoute(polyligne, Polyligne.decoder(passagesEncodes));
    }
}
