package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Ce que l'application d'un plan de routes change aux assignations (critère 6.5 du Devis, ADR-0069) : chaque
 * intervention placée sur la route d'un intervenant lui revient. Calcul pur, sur l'état des occurrences que lit
 * l'application; rien n'est deviné — une intervention conjointe, commencée ou qui n'est plus prévue reste telle
 * quelle, et se dit avec sa raison.
 */
public final class ApplicationDuPlan {

    private ApplicationDuPlan() {
    }

    /** Pourquoi une intervention du plan n'est pas réaffectée. */
    public enum RaisonDeMaintien {
        INTROUVABLE("L'intervention n'existe plus."),
        NON_PREVUE("L'intervention est annulée ou suspendue."),
        COMMENCEE("L'intervention est déjà commencée."),
        CONJOINTE("Intervention conjointe : à réaffecter à la main.");

        private final String enClair;

        RaisonDeMaintien(String enClair) {
            this.enClair = enClair;
        }

        public String enClair() {
            return enClair;
        }
    }

    /**
     * L'état d'une occurrence au moment d'appliquer le plan.
     *
     * @param commencee vrai si son début est passé
     */
    public record EtatDeLOccurrence(Set<String> intervenants, boolean prevue, boolean commencee) {

        public EtatDeLOccurrence {
            intervenants = Set.copyOf(intervenants);
        }
    }

    /** L'intervention revient à {@code entrant}; {@code sortant}, s'il y en a un, la quitte. */
    public record Changement(UUID occurrence, Optional<String> sortant, String entrant) {
    }

    public record Maintien(UUID occurrence, String intervenant, RaisonDeMaintien raison) {
    }

    public record Resultat(List<Changement> changements, List<Maintien> maintenues) {

        public Resultat {
            changements = List.copyOf(changements);
            maintenues = List.copyOf(maintenues);
        }
    }

    public static Resultat calculer(PlanDeRoutes plan, Map<UUID, EtatDeLOccurrence> etats) {
        if (plan == null || etats == null) {
            throw new RegleMetierViolee("refus.domaine.route.plan-applique-etat-interventions",
                    "Un plan s'applique à l'état de ses interventions.");
        }
        List<Changement> changements = new ArrayList<>();
        List<Maintien> maintenues = new ArrayList<>();
        for (PlanDeRoutes.Route route : plan.routes()) {
            for (PlanDeRoutes.Etape etape : route.etapes()) {
                EtatDeLOccurrence etat = etats.get(etape.occurrence());
                Optional<RaisonDeMaintien> raison = raison(etat, route.intervenant());
                if (raison.isPresent()) {
                    maintenues.add(new Maintien(etape.occurrence(), route.intervenant(), raison.get()));
                } else if (!etat.intervenants().contains(route.intervenant())) {
                    changements.add(new Changement(etape.occurrence(), etat.intervenants().stream().findFirst(),
                            route.intervenant()));
                }
            }
        }
        return new Resultat(changements, maintenues);
    }

    private static Optional<RaisonDeMaintien> raison(EtatDeLOccurrence etat, String intervenant) {
        if (etat == null) {
            return Optional.of(RaisonDeMaintien.INTROUVABLE);
        }
        if (!etat.prevue()) {
            return Optional.of(RaisonDeMaintien.NON_PREVUE);
        }
        if (etat.intervenants().contains(intervenant)) {
            return Optional.empty();
        }
        if (etat.commencee()) {
            return Optional.of(RaisonDeMaintien.COMMENCEE);
        }
        return etat.intervenants().size() > 1 ? Optional.of(RaisonDeMaintien.CONJOINTE) : Optional.empty();
    }
}
