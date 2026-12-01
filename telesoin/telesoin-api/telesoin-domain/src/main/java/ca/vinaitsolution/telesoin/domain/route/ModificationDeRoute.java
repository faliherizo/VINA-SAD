package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * La modification d'une route à la main par le répartiteur (critère 6.2 du Devis, ADR-0073) : l'ordre de ses visites,
 * et les visites qu'il y amène d'une autre route ou des non affectées. Les heures se recalculent sur la matrice des
 * déplacements, comme l'optimiseur le ferait; une visite qui arriverait après sa fenêtre, un quart dépassé ou une
 * compétence manquante refusent la modification. Rien ne se perd : une visite ne quitte une route qu'en entrant dans
 * une autre. Calcul pur.
 */
public final class ModificationDeRoute {

    private ModificationDeRoute() {
    }

    /** Le plan où la route de cet intervenant suit cet ordre; les routes qui lui cèdent une visite sont recalculées. */
    public static PlanDeRoutes modifier(PlanDeRoutes plan, ProblemeDeRoutes probleme, MatriceDeDeplacements matrice,
                                        String intervenant, List<UUID> ordre) {
        if (ordre == null || ordre.isEmpty() || new HashSet<>(ordre).size() != ordre.size()) {
            throw new RegleMetierViolee("refus.domaine.route.ordre-route-nomme-visites-chacune-fois",
                    "L'ordre d'une route nomme ses visites, chacune une fois.");
        }
        Optional<PlanDeRoutes.Route> actuelle = plan.routes().stream()
                .filter(route -> route.intervenant().equals(intervenant)).findFirst();
        actuelle.ifPresent(route -> route.etapes().stream().map(PlanDeRoutes.Etape::occurrence)
                .filter(occurrence -> !ordre.contains(occurrence)).findFirst().ifPresent(occurrence -> {
                    throw new RegleMetierViolee("refus.domaine.route.visite-quitte-route-entrant-autre-deplacez-vers",
                            "Une visite ne quitte une route qu'en entrant dans une autre : "
                            + "déplacez-la vers la route qui doit l'accueillir.");
                }));
        Set<UUID> amenees = new HashSet<>(ordre);
        List<PlanDeRoutes.Route> routes = new ArrayList<>();
        routes.add(recalculer(probleme, matrice, intervenant, ordre));
        plan.routes().stream().filter(route -> !route.intervenant().equals(intervenant)).forEach(route -> {
            List<UUID> restantes = route.etapes().stream().map(PlanDeRoutes.Etape::occurrence)
                    .filter(occurrence -> !amenees.contains(occurrence)).toList();
            if (restantes.size() == route.etapes().size()) {
                routes.add(route);
            } else if (!restantes.isEmpty()) {
                routes.add(recalculer(probleme, matrice, route.intervenant(), restantes));
            }
        });
        return new PlanDeRoutes(routes, plan.nonAffectees().stream()
                .filter(laissee -> !amenees.contains(laissee.occurrence())).toList());
    }

    /** La route de cet intervenant dans cet ordre : chaque arrivée au plus tôt, dans sa fenêtre et dans le quart. */
    static PlanDeRoutes.Route recalculer(ProblemeDeRoutes probleme, MatriceDeDeplacements matrice, String intervenant,
                                         List<UUID> ordre) {
        int rangDeLaRessource = rangDe(probleme, intervenant);
        ProblemeDeRoutes.Ressource ressource = probleme.ressources().get(rangDeLaRessource);
        int precedent = probleme.rangDuDepart(rangDeLaRessource);
        Instant libre = ressource.debut();
        List<PlanDeRoutes.Etape> etapes = new ArrayList<>();
        for (UUID occurrence : ordre) {
            int rangDeLArret = rangDe(probleme, occurrence);
            ProblemeDeRoutes.Arret arret = probleme.arrets().get(rangDeLArret);
            if (!ressource.tient(arret.competences())) {
                throw new RegleMetierViolee("refus.domaine.route.tient-competences-visite-requiert",
                        "« {{intervenant}} » ne tient pas les compétences que la visite {{etapes}} requiert.",
                        ParametreDeRefus.texte("intervenant", String.valueOf(intervenant)),
                        ParametreDeRefus.texte("etapes", String.valueOf(etapes.size() + 1)));
            }
            int point = probleme.rangDeLArret(rangDeLArret);
            long trajet = matrice.duree(precedent, point);
            Instant auPlusTot = libre.plusSeconds(trajet);
            Instant arrivee = auPlusTot.isBefore(arret.debut()) ? arret.debut() : auPlusTot;
            if (arrivee.isAfter(arret.fin())) {
                throw new RegleMetierViolee("refus.domaine.route.ordre-visite-arriverait-apres-fenetre",
                        "Dans cet ordre, la visite {{etapes}} arriverait après sa fenêtre.",
                        ParametreDeRefus.texte("etapes", String.valueOf(etapes.size() + 1)));
            }
            Instant depart = arrivee.plus(arret.duree());
            etapes.add(new PlanDeRoutes.Etape(occurrence, arrivee, depart, trajet, matrice.distance(precedent, point)));
            precedent = point;
            libre = depart;
        }
        int arrivee = probleme.rangDuDepart(rangDeLaRessource) + 1;
        if (libre.plusSeconds(matrice.duree(precedent, arrivee)).isAfter(ressource.fin())) {
            throw new RegleMetierViolee("refus.domaine.route.ordre-route-depasserait-quart",
                    "Dans cet ordre, la route de « {{intervenant}} » dépasserait son quart.",
                    ParametreDeRefus.texte("intervenant", String.valueOf(intervenant)));
        }
        return new PlanDeRoutes.Route(intervenant, etapes, matrice.duree(precedent, arrivee),
                matrice.distance(precedent, arrivee));
    }

    private static int rangDe(ProblemeDeRoutes probleme, String intervenant) {
        for (int rang = 0; rang < probleme.ressources().size(); rang++) {
            if (probleme.ressources().get(rang).intervenant().equals(intervenant)) {
                return rang;
            }
        }
        throw new RegleMetierViolee("refus.domaine.route.travaille-jour-aucune-route-peut-lui-etre",
                "« {{intervenant}} » ne travaille pas ce jour-là : aucune route ne peut lui être confiée.",
                ParametreDeRefus.texte("intervenant", String.valueOf(intervenant)));
    }

    private static int rangDe(ProblemeDeRoutes probleme, UUID occurrence) {
        for (int rang = 0; rang < probleme.arrets().size(); rang++) {
            if (probleme.arrets().get(rang).occurrence().equals(occurrence)) {
                return rang;
            }
        }
        throw new RegleMetierViolee("refus.domaine.route.visite-ordre-plus-placer-jour-lieu-introuvable",
                "Une visite de l'ordre n'est plus à placer ce jour-là, ou son lieu est introuvable : "
                + "relancez l'optimisation.");
    }
}
