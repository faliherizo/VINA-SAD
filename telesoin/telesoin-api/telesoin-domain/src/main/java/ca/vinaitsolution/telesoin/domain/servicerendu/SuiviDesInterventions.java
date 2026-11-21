package ca.vinaitsolution.telesoin.domain.servicerendu;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Le suivi des interventions d'une équipe sur une période (critère 5.6 du Devis, ADR-0051) : chacune avec son
 * état dérivé, le décompte par état, et les filtres par intervenant et par état.
 */
public record SuiviDesInterventions(List<InterventionSuivie> interventions) {

    public SuiviDesInterventions {
        interventions = interventions == null ? List.of() : List.copyOf(interventions);
    }

    /** Le nombre d'interventions dans chaque état, tous les états présents — zéro compris —, dans leur ordre. */
    public Map<EtatDeLIntervention, Long> decompte() {
        Map<EtatDeLIntervention, Long> parEtat = new EnumMap<>(EtatDeLIntervention.class);
        for (EtatDeLIntervention etat : EtatDeLIntervention.values()) {
            parEtat.put(etat, 0L);
        }
        interventions.forEach(une -> parEtat.merge(une.etat(), 1L, Long::sum));
        return Collections.unmodifiableMap(parEtat);
    }

    /** Les interventions où cet intervenant participe; toutes si aucun n'est nommé. */
    public SuiviDesInterventions deLIntervenant(String intervenant) {
        if (intervenant == null || intervenant.isBlank()) {
            return this;
        }
        return new SuiviDesInterventions(interventions.stream()
                .filter(une -> une.prevue().intervenants().contains(intervenant.strip())).toList());
    }

    /** Les interventions dans cet état; toutes si aucun n'est nommé. */
    public SuiviDesInterventions dansLEtat(EtatDeLIntervention etat) {
        if (etat == null) {
            return this;
        }
        return new SuiviDesInterventions(interventions.stream().filter(une -> une.etat() == etat).toList());
    }

    /** Tous les intervenants qui participent à l'une des interventions, par ordre alphabétique. */
    public Set<String> intervenants() {
        TreeSet<String> tous = interventions.stream().flatMap(une -> une.prevue().intervenants().stream())
                .collect(Collectors.toCollection(TreeSet::new));
        return Collections.unmodifiableSet(tous);
    }
}
