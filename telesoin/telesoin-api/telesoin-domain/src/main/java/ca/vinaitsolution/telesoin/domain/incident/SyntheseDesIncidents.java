package ca.vinaitsolution.telesoin.domain.incident;

import ca.vinaitsolution.telesoin.domain.partage.FenetreTemporelle;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * La rubrique « incidents significatifs » du rapport d'exploitation pour une période (Devis 13.8; ADR-0100) : les
 * incidents survenus, leur nombre par gravité, ceux encore en cours, ceux dont le rétablissement a dépassé la cible
 * de leur gravité, et le plus long rétablissement. Toutes les gravités figurent, à zéro s'il le faut : un rapport
 * qui tait une ligne ne dit pas qu'elle est vide.
 */
public record SyntheseDesIncidents(FenetreTemporelle periode, List<IncidentDExploitation> incidents,
                                   Map<GraviteDIncident, Long> parGravite, long enCours, long ciblesDepassees,
                                   Optional<Duration> plusLongRetablissement) {

    public SyntheseDesIncidents {
        incidents = List.copyOf(incidents);
        parGravite = Collections.unmodifiableMap(new EnumMap<>(parGravite));
    }

    /** La synthèse des incidents de la période, évalués à l'instant donné. */
    public static SyntheseDesIncidents de(FenetreTemporelle periode, List<IncidentDExploitation> incidents,
                                          Instant maintenant) {
        Map<GraviteDIncident, Long> parGravite = new EnumMap<>(Arrays.stream(GraviteDIncident.values())
                .collect(Collectors.toMap(Function.identity(), gravite -> 0L)));
        incidents.forEach(incident -> parGravite.merge(incident.gravite(), 1L, Long::sum));
        return new SyntheseDesIncidents(periode, incidents, parGravite,
                incidents.stream().filter(IncidentDExploitation::estEnCours).count(),
                incidents.stream().filter(incident -> incident.respectDeLaCible(maintenant) == RespectDeLaCible.DEPASSEE)
                        .count(),
                incidents.stream().flatMap(incident -> incident.dureeDeRetablissement().stream())
                        .max(Duration::compareTo));
    }
}
