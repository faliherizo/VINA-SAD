package ca.vinaitsolution.telesoin.domain.charge;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.Collection;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Qui suit qui, un jour donné (critère 5.10, ADR-0045) : les usagers distincts de chaque intervenant, sur les
 * attributions actives. Un usager attribué deux fois au même intervenant — ce que la règle d'attribution
 * empêche, mais qu'un historique repris pourrait contenir — ne compte qu'une fois.
 */
public record RepartitionDesCas(Map<String, Set<IdentifiantUsager>> parIntervenant) {

    public RepartitionDesCas {
        parIntervenant = Map.copyOf(parIntervenant.entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entree -> Set.copyOf(entree.getValue()))));
    }

    public static RepartitionDesCas de(Collection<AttributionDeCas> actives) {
        Map<String, Set<IdentifiantUsager>> parIntervenant = new TreeMap<>();
        actives.forEach(attribution -> parIntervenant.computeIfAbsent(attribution.intervenant(),
                intervenant -> new HashSet<>()).add(attribution.usager()));
        return new RepartitionDesCas(parIntervenant);
    }

    public Set<IdentifiantUsager> usagersDe(String intervenant) {
        return parIntervenant.getOrDefault(intervenant, Set.of());
    }

    public Set<String> intervenants() {
        return parIntervenant.keySet();
    }

    /** Les usagers qui ont au moins un intervenant attribué. */
    public Set<IdentifiantUsager> usagers() {
        return parIntervenant.values().stream().flatMap(Set::stream).collect(Collectors.toUnmodifiableSet());
    }
}
