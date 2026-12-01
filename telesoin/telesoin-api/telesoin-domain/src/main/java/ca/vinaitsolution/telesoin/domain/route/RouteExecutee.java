package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * La route exécutée, comparée à la route planifiée (critère 6.6 du Devis, ADR-0070) : pour chaque étape, l'arrivée
 * et le départ réels — le début et la fin du service rendu confirmé —, l'écart à l'arrivée prévue, et le rang réel
 * parmi les visites réalisées. Calcul pur : rien n'est lu ni écrit ici.
 */
public final class RouteExecutee {

    private RouteExecutee() {
    }

    /** La ponctualité d'une étape, au regard de la tolérance de l'établissement. */
    public enum Ponctualite {
        A_L_HEURE("À l'heure"),
        EN_RETARD("Arrivée en retard"),
        EN_AVANCE("Arrivée en avance"),
        NON_CONSTATEE("Non constatée : aucun service rendu confirmé");

        private final String enClair;

        Ponctualite(String enClair) {
            this.enClair = enClair;
        }

        public String enClair() {
            return enClair;
        }
    }

    /**
     * Une étape de la route, prévue et réelle.
     *
     * @param ecartMinutes l'écart à l'arrivée prévue, en minutes : positif en retard, négatif en avance
     * @param horsSequence vrai si la visite a été faite à un autre rang que prévu, parmi les visites réalisées
     */
    public record EtapeExecutee(UUID occurrence, int rangPrevu, Instant arriveePrevue, Instant departPrevu,
                                Optional<Intervalle> reelle, Optional<Integer> rangReel, Ponctualite ponctualite,
                                long ecartMinutes, boolean horsSequence) {

        /** Vrai si l'étape s'écarte du plan : hors tolérance, non constatée, ou faite à un autre rang. */
        public boolean aJustifier() {
            return ponctualite != Ponctualite.A_L_HEURE || horsSequence;
        }
    }

    /** Les étapes de la route, dans l'ordre prévu, comparées aux visites réellement faites. */
    public static List<EtapeExecutee> comparer(PlanDeRoutes.Route route, Map<UUID, Intervalle> reelles,
                                               Duration tolerance) {
        if (tolerance == null || tolerance.isNegative()) {
            throw new RegleMetierViolee("refus.domaine.route.tolerance-ecart-route-duree-positive-nulle",
                    "La tolérance d'écart d'une route est une durée positive ou nulle.");
        }
        List<UUID> prevues = route.etapes().stream().map(PlanDeRoutes.Etape::occurrence)
                .filter(reelles::containsKey).toList();
        List<UUID> faites = prevues.stream().sorted(Comparator.comparing(occurrence -> reelles.get(occurrence).debut()))
                .toList();
        List<EtapeExecutee> etapes = new ArrayList<>();
        for (int rang = 0; rang < route.etapes().size(); rang++) {
            PlanDeRoutes.Etape etape = route.etapes().get(rang);
            Intervalle reelle = reelles.get(etape.occurrence());
            if (reelle == null) {
                etapes.add(new EtapeExecutee(etape.occurrence(), rang + 1, etape.arrivee(), etape.depart(),
                        Optional.empty(), Optional.empty(), Ponctualite.NON_CONSTATEE, 0, false));
                continue;
            }
            long ecart = Duration.between(etape.arrivee(), reelle.debut()).toMinutes();
            int rangReel = faites.indexOf(etape.occurrence());
            etapes.add(new EtapeExecutee(etape.occurrence(), rang + 1, etape.arrivee(), etape.depart(),
                    Optional.of(reelle), Optional.of(rangReel + 1), ponctualite(ecart, tolerance), ecart,
                    rangReel != prevues.indexOf(etape.occurrence())));
        }
        return etapes;
    }

    private static Ponctualite ponctualite(long ecartMinutes, Duration tolerance) {
        if (Math.abs(ecartMinutes) <= tolerance.toMinutes()) {
            return Ponctualite.A_L_HEURE;
        }
        return ecartMinutes > 0 ? Ponctualite.EN_RETARD : Ponctualite.EN_AVANCE;
    }
}
