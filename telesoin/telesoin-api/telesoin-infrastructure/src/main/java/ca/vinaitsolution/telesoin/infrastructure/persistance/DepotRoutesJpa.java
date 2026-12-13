package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.route.DepotRoutes;
import ca.vinaitsolution.telesoin.domain.route.PlanDeRoutes;
import ca.vinaitsolution.telesoin.domain.route.VersionDePlan;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Plans de routes versionnés et verrous du répartiteur (critères 6.2, 6.6; ADR-0062, Liquibase 106; ADR-0229), en
 * ajout seul. Deux versions concurrentes d'un même jour ne prennent pas le même numéro : la contrainte d'unicité de la
 * base refuse la seconde.
 */
@Repository
public class DepotRoutesJpa implements DepotRoutes {

    private final VersionsDePlansDeRoutesRepository versions;
    private final RoutesDesVersions routes;
    private final InterventionsNonAffecteesRepository nonAffectees;
    private final VerrousDeRoutesRepository verrous;

    public DepotRoutesJpa(VersionsDePlansDeRoutesRepository versions, RoutesDesVersions routes,
                          InterventionsNonAffecteesRepository nonAffectees, VerrousDeRoutesRepository verrous) {
        this.versions = versions;
        this.routes = routes;
        this.nonAffectees = nonAffectees;
        this.verrous = verrous;
    }

    @Override
    @Transactional
    public void ajouter(VersionDePlan version) {
        versions.saveAndFlush(VersionDePlanDeRoutesJpa.de(version));
        routes.inscrire(version);
        String etablissement = version.etablissement().code();
        nonAffectees.saveAll(version.plan().nonAffectees().stream()
                .map(laissee -> InterventionNonAffecteeJpa.de(version.identifiant(), etablissement, laissee)).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VersionDePlan> derniere(ContexteAutorisation contexte, IdentifiantEquipe equipe, LocalDate jour) {
        return versions.findFirstByEtablissementAndEquipeAndJourOrderByNumeroDesc(contexte.etablissement().code(),
                equipe.valeur(), jour).map(lue -> lue.versDomaine(new PlanDeRoutes(routes.routes(lue.identifiant()),
                nonAffectees.findByVersionOrderByOccurrenceAsc(lue.identifiant()).stream()
                        .map(InterventionNonAffecteeJpa::versDomaine).toList())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PlanDeRoutes.Route> routeDe(ContexteAutorisation contexte, String intervenant, LocalDate jour) {
        return versions.dernieresOuFigure(contexte.etablissement().code(), intervenant, jour, Limit.of(1)).stream()
                .findFirst().flatMap(version -> routes.route(version, intervenant));
    }

    @Override
    @Transactional
    public void verrouiller(ContexteAutorisation contexte, UUID occurrence, Optional<String> intervenant, String par,
                            Instant le) {
        verrous.save(VerrouDeRouteJpa.de(UUID.randomUUID(), contexte.etablissement().code(), occurrence, intervenant,
                new VerrouDeRouteJpa.Pose(par, le)));
    }

    /** Le plus récent verrou de chaque intervention fait foi; une intervention libérée n'en a plus. */
    @Override
    @Transactional(readOnly = true)
    public Map<UUID, String> verrous(ContexteAutorisation contexte, Collection<UUID> occurrences) {
        if (occurrences.isEmpty()) {
            return Map.of();
        }
        Map<UUID, String> enVigueur = new HashMap<>();
        Set<UUID> vues = new HashSet<>();
        verrous.findByEtablissementAndOccurrenceInOrderByOccurrenceAscLeDescIdentifiantAsc(
                        contexte.etablissement().code(), occurrences).stream()
                .filter(verrou -> vues.add(verrou.occurrence()))
                .forEach(verrou -> verrou.intervenant().ifPresent(chez -> enVigueur.put(verrou.occurrence(), chez)));
        return enVigueur;
    }
}
