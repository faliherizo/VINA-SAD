package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.RouteSansTrace;
import ca.vinaitsolution.telesoin.domain.route.TailleDeLot;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Component;

/**
 * Les routes d'une version de plan (critères 6.3, 6.6; Liquibase 106, 144, 196; ADR-0229) : ses étapes, rangées dans
 * l'ordre, et son retour, qui porte le tracé. Les plans de routes ({@link DepotRoutesJpa}) et la reprise des tracés
 * ({@link DepotTracesReconstitueesJpa}) les écrivent et les relisent par ici; les transactions sont les leurs.
 */
@Component
class RoutesDesVersions {

    private final EtapesDeRoutesRepository etapes;
    private final RetoursDeRoutesRepository retours;

    RoutesDesVersions(EtapesDeRoutesRepository etapes, RetoursDeRoutesRepository retours) {
        this.etapes = etapes;
        this.retours = retours;
    }

    /** Inscrit chaque route de la version : ses étapes à leur rang, à partir de 1, puis son retour. */
    void inscrire(VersionDePlan version) {
        String etablissement = version.etablissement().code();
        for (PlanDeRoutes.Route route : version.plan().routes()) {
            EtapeDeRouteJpa.RouteDUneVersion cle = new EtapeDeRouteJpa.RouteDUneVersion(version.identifiant(),
                    etablissement, route.intervenant());
            etapes.saveAll(IntStream.range(0, route.etapes().size())
                    .mapToObj(rang -> EtapeDeRouteJpa.de(cle, rang + 1, route.etapes().get(rang))).toList());
            retours.save(RetourDeRouteJpa.de(version.identifiant(), etablissement, route));
        }
    }

    /** Toutes les routes de la version, par intervenant. */
    List<PlanDeRoutes.Route> routes(UUID version) {
        Map<String, List<PlanDeRoutes.Etape>> parIntervenant = new HashMap<>();
        etapes.findByVersionInOrderByVersionAscIntervenantAscRangAsc(List.of(version)).forEach(etape -> parIntervenant
                .computeIfAbsent(etape.intervenant(), cle -> new ArrayList<>()).add(etape.versDomaine()));
        return retours.deLaVersion(version).stream().map(lu -> route(lu, parIntervenant.getOrDefault(
                lu.retour().intervenant(), List.of()))).toList();
    }

    /** La route de cet intervenant dans la version, s'il en a une. */
    Optional<PlanDeRoutes.Route> route(UUID version, String intervenant) {
        List<PlanDeRoutes.Etape> siennes = etapes.findByVersionAndIntervenantOrderByRangAsc(version, intervenant)
                .stream().map(EtapeDeRouteJpa::versDomaine).toList();
        return retours.deLIntervenant(version, intervenant).stream().findFirst().map(lu -> route(lu, siennes));
    }

    /** Au plus {@code lot} routes de l'établissement sans tracé et jamais reprises, des plus anciennes aux plus récentes. */
    List<RouteSansTrace> sansTrace(String etablissement, TailleDeLot lot) {
        List<RetoursDeRoutesRepository.RetourSansTrace> sans = retours.sansTrace(etablissement,
                Limit.of(lot.valeur()));
        if (sans.isEmpty()) {
            return List.of();
        }
        Map<String, List<PlanDeRoutes.Etape>> parRoute = new HashMap<>();
        etapes.findByVersionInOrderByVersionAscIntervenantAscRangAsc(sans.stream()
                        .map(retour -> retour.retour().version()).distinct().toList())
                .forEach(etape -> parRoute.computeIfAbsent(cle(etape.version(), etape.intervenant()),
                        cle -> new ArrayList<>()).add(etape.versDomaine()));
        return sans.stream().map(retour -> new RouteSansTrace(retour.version().identifiant(),
                retour.version().equipe(), retour.version().jour(), route(new RetoursDeRoutesRepository.RetourLu(
                        retour.retour(), null), parRoute.getOrDefault(cle(retour.retour().version(),
                        retour.retour().intervenant()), List.of())))).toList();
    }

    private static PlanDeRoutes.Route route(RetoursDeRoutesRepository.RetourLu lu, List<PlanDeRoutes.Etape> etapes) {
        return lu.retour().versDomaine(etapes, Optional.ofNullable(lu.reconstitue())
                .flatMap(TraceReconstitueeJpa::trace));
    }

    private static String cle(UUID version, String intervenant) {
        return version + "/" + intervenant;
    }
}
