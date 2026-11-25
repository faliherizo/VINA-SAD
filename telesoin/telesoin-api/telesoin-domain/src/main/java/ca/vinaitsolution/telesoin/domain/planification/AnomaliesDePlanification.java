package ca.vinaitsolution.telesoin.domain.planification;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Les anomalies de planification d'une équipe qu'il faut signaler à ses responsables (critère 6.7 du Devis,
 * ADR-0072) : une intervention prévue que personne ne tient, et deux interventions prévues d'un même intervenant qui se
 * chevauchent. Calcul pur, sur les occurrences qu'on lui donne; les interventions qu'aucune route n'a pu accueillir
 * viennent du plan de routes.
 */
public final class AnomaliesDePlanification {

    private AnomaliesDePlanification() {
    }

    /** La nature d'une anomalie. */
    public enum Nature {
        NON_ASSIGNEE("Intervention prévue que personne ne tient"),
        CHEVAUCHEMENT("Deux interventions prévues du même intervenant se chevauchent"),
        IMPOSSIBLE_A_PLACER("Aucune route n'a pu accueillir l'intervention");

        private final String enClair;

        Nature(String enClair) {
            this.enClair = enClair;
        }

        public String enClair() {
            return enClair;
        }
    }

    /**
     * Une anomalie : l'occurrence en cause et, pour un chevauchement, l'intervenant et l'autre occurrence.
     *
     * @param autre l'occurrence chevauchée, la première par son début
     */
    public record Anomalie(UUID occurrence, Nature nature, Optional<String> intervenant, Optional<UUID> autre) {

        public Anomalie {
            intervenant = intervenant == null ? Optional.empty() : intervenant;
            autre = autre == null ? Optional.empty() : autre;
        }

        /**
         * Ce qui désigne cette anomalie d'un passage à l'autre de la veille (critère 6.7, ADR-0109) : son
         * occurrence, sa nature et, pour un chevauchement, l'intervenant et l'autre occurrence. Condensée en un
         * identifiant de taille fixe, déterministe, pour tenir dans la clé d'idempotence de la boîte d'envoi : la
         * même anomalie relevée deux fois ne s'annonce qu'une fois.
         */
        public String empreinte() {
            String designation = String.join("|", occurrence.toString(), nature.name(), intervenant.orElse(""),
                    autre.map(UUID::toString).orElse(""));
            return UUID.nameUUIDFromBytes(designation.getBytes(StandardCharsets.UTF_8)).toString();
        }
    }

    /** Les anomalies de ces occurrences : seules les prévues comptent; chaque chevauchement est dit une fois. */
    public static List<Anomalie> detecter(List<OccurrenceDIntervention> occurrences) {
        List<OccurrenceDIntervention> prevues = occurrences.stream().filter(OccurrenceDIntervention::estPrevue)
                .sorted(Comparator.comparing((OccurrenceDIntervention une) -> une.periode().debut())
                        .thenComparing(une -> une.identifiant().toString()))
                .toList();
        List<Anomalie> anomalies = new ArrayList<>();
        prevues.stream().filter(prevue -> prevue.intervenants().isEmpty()).forEach(prevue -> anomalies.add(
                new Anomalie(prevue.identifiant(), Nature.NON_ASSIGNEE, Optional.empty(), Optional.empty())));
        Map<String, List<OccurrenceDIntervention>> parIntervenant = new TreeMap<>();
        prevues.forEach(prevue -> prevue.intervenants().forEach(intervenant -> parIntervenant
                .computeIfAbsent(intervenant, cle -> new ArrayList<>()).add(prevue)));
        parIntervenant.forEach((intervenant, siennes) -> chevauchements(intervenant, siennes, anomalies));
        return anomalies;
    }

    private static void chevauchements(String intervenant, List<OccurrenceDIntervention> siennes,
                                       List<Anomalie> anomalies) {
        for (int rang = 1; rang < siennes.size(); rang++) {
            OccurrenceDIntervention courante = siennes.get(rang);
            siennes.subList(0, rang).stream().filter(avant -> avant.periode().chevauche(courante.periode()))
                    .findFirst().ifPresent(avant -> anomalies.add(new Anomalie(courante.identifiant(),
                            Nature.CHEVAUCHEMENT, Optional.of(intervenant), Optional.of(avant.identifiant()))));
        }
    }
}
