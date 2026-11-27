package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Une route d'une version de plan restée sans tracé (critère 6.3, ADR-0144) — un plan antérieur au tracé
 * (ADR-0104), ou dont le moteur ne répondait pas à la planification —, avec ce qu'il faut pour la retracer : l'équipe et
 * le jour de sa version, ses visites dans l'ordre planifié.
 */
public record RouteSansTrace(UUID version, IdentifiantEquipe equipe, LocalDate jour, PlanDeRoutes.Route route) {

    public RouteSansTrace {
        if (version == null || equipe == null || jour == null || route == null) {
            throw new RegleMetierViolee("refus.domaine.route.route-sans-trace-porte-sa-version",
                    "Une route à retracer porte sa version, son équipe, son jour et sa route.");
        }
        if (route.trace().isPresent()) {
            throw new RegleMetierViolee("refus.domaine.route.route-a-retracer-sans-trace",
                    "Une route qui a déjà son tracé ne se retrace pas.");
        }
    }

    public String intervenant() {
        return route.intervenant();
    }

    /** Les visites de la route, dans l'ordre planifié : celui que le tracé suivra. */
    public List<UUID> visites() {
        return route.etapes().stream().map(PlanDeRoutes.Etape::occurrence).toList();
    }
}
