package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Ce que les plans de l'usager visent à un jour donné (critère 4.4, US-614, ADR-0217) : les problématiques et les
 * objectifs des éléments <strong>actifs</strong> de la version en vigueur de chacun de ses plans.
 *
 * <p>Un élément atteint ou cessé ne se reprend pas : un formulaire qui demande le plan en vigueur veut ce sur quoi
 * l'équipe travaille encore. Une version à venir non plus : elle ne vaut pas encore. La date de la donnée est
 * l'enregistrement le plus récent parmi les versions retenues — c'est lui qui a fixé ce que l'on reprend.
 *
 * @param problematiques les problématiques, une par élément, sans doublon, dans l'ordre des plans
 * @param objectifs      les objectifs, de même
 * @param arreteA        l'instant d'enregistrement de la plus récente des versions retenues
 */
public record PlanEnVigueur(List<String> problematiques, List<String> objectifs, Instant arreteA) {

    public PlanEnVigueur {
        problematiques = List.copyOf(problematiques == null ? List.of() : problematiques);
        objectifs = List.copyOf(objectifs == null ? List.of() : objectifs);
        if (problematiques.isEmpty() || objectifs.isEmpty() || arreteA == null) {
            throw new RegleMetierViolee("refus.domaine.plan.plan-en-vigueur-porte-problematique-objectif",
                    "Un plan en vigueur porte au moins une problématique, un objectif et l'instant qui l'a arrêté.");
        }
    }

    /** Ce que ces plans visent ce jour-là; rien si aucun n'a d'élément actif en vigueur. */
    public static Optional<PlanEnVigueur> parmi(Collection<PlanDIntervention> plans, LocalDate jour) {
        Set<String> problematiques = new LinkedHashSet<>();
        Set<String> objectifs = new LinkedHashSet<>();
        Instant arrete = null;
        for (PlanDIntervention plan : plans) {
            Optional<VersionDuPlan> enVigueur = plan.enVigueurAu(jour);
            List<ElementDuPlan> actifs = enVigueur.map(PlanEnVigueur::actifs).orElse(List.of());
            if (actifs.isEmpty()) {
                continue;
            }
            actifs.forEach(element -> {
                problematiques.add(element.intention().problematique());
                objectifs.add(element.intention().objectif());
            });
            Instant enregistree = enVigueur.get().enregistreeA();
            arrete = arrete == null || enregistree.isAfter(arrete) ? enregistree : arrete;
        }
        return arrete == null ? Optional.empty()
                : Optional.of(new PlanEnVigueur(new ArrayList<>(problematiques), new ArrayList<>(objectifs), arrete));
    }

    private static List<ElementDuPlan> actifs(VersionDuPlan version) {
        return version.elements().stream().filter(element -> element.etat() == EtatDeLElement.ACTIF).toList();
    }
}
