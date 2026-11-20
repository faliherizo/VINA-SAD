package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.planification.Conflit;
import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation;
import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Prépare et fait les contrôles d'une assignation sur une ou plusieurs occurrences (critère 5.3,
 * ADR-0040) : les autres occurrences des intervenants, leur disponibilité (lot E1), leurs compétences et
 * leurs permissions sont lues une fois pour toutes les occurrences, puis chaque paire occurrence ×
 * intervenant passe par la fonction pure du domaine.
 *
 * <p>La disponibilité se lit par tranches de {@value #JOURS_PAR_LECTURE} jours : son port en refuse plus
 * d'un trimestre à la fois, et une série peut couvrir un an.
 */
final class ControleurDesAssignations {

    static final int JOURS_PAR_LECTURE = 90;

    private final AccesALaPlanification acces;

    ControleurDesAssignations(AccesALaPlanification acces) {
        this.acces = acces;
    }

    /** Un intervenant à placer sur une occurrence. */
    record Placement(OccurrenceDIntervention occurrence, String intervenant) {
    }

    /** Les conflits de chaque placement, dans l'ordre reçu; un placement sans conflit a une liste vide. */
    Map<Placement, List<Conflit>> controler(ContexteAutorisation contexte, List<Placement> placements,
                                            Set<IdentifiantValeur> requises) {
        Map<Placement, List<Conflit>> resultat = new LinkedHashMap<>();
        if (placements.isEmpty()) {
            return resultat;
        }
        Set<String> intervenants = placements.stream().map(Placement::intervenant)
                .collect(Collectors.toCollection(TreeSet::new));
        Set<UUID> cibles = placements.stream().map(placement -> placement.occurrence().identifiant())
                .collect(Collectors.toSet());
        SourcesDeLaPlanification sources = acces.sources();
        Map<String, List<Intervalle>> occupations = occupations(contexte, placements, intervenants, cibles);
        List<Tranche> tranches = disponibilites(contexte, placements, intervenants);
        Map<String, Set<IdentifiantValeur>> detenues = sources.competences().deChacun(contexte, intervenants);
        Map<String, Boolean> permissions = new HashMap<>();
        intervenants.forEach(intervenant -> permissions.put(intervenant, sources.controles().permissions()
                .detient(contexte, intervenant, AccesALaPlanification.REALISER)));
        RegleDesConflits regle = sources.controles().regles().apply(contexte.etablissement());
        for (Placement placement : placements) {
            String qui = placement.intervenant();
            Situation situation = new Situation(qui, placement.occurrence().periode(),
                    occupations.getOrDefault(qui, List.of()), tranche(tranches, placement).get(qui),
                    detenues.getOrDefault(qui, Set.of()), requises, permissions.get(qui));
            resultat.put(placement, ControleDeLAssignation.controler(situation, regle));
        }
        return resultat;
    }

    private Map<String, List<Intervalle>> occupations(ContexteAutorisation contexte, List<Placement> placements,
                                                      Set<String> intervenants, Set<UUID> cibles) {
        Instant debut = placements.stream().map(placement -> placement.occurrence().periode().debut())
                .min(Comparator.naturalOrder()).orElseThrow();
        Instant fin = placements.stream().map(placement -> placement.occurrence().periode().fin())
                .max(Comparator.naturalOrder()).orElseThrow();
        Map<String, List<Intervalle>> occupations = new HashMap<>();
        acces.sources().interventions().deParticipants(contexte, intervenants, new Intervalle(debut, fin)).stream()
                // Une occurrence suspendue avec les services de son usager n'occupe plus ses participants (ADR-0044).
                .filter(OccurrenceDIntervention::estPrevue)
                .filter(occurrence -> !cibles.contains(occurrence.identifiant()))
                .forEach(occurrence -> occurrence.intervenants().stream().filter(intervenants::contains)
                        .forEach(intervenant -> occupations.computeIfAbsent(intervenant, cle -> new ArrayList<>())
                                .add(occurrence.periode())));
        return occupations;
    }

    /** Une lecture de disponibilité, du premier au dernier jour compris. */
    private record Tranche(LocalDate du, LocalDate au, Map<String, DisponibiliteEffective> disponibilites) {
    }

    private List<Tranche> disponibilites(ContexteAutorisation contexte, List<Placement> placements,
                                         Set<String> intervenants) {
        List<LocalDate> jours = placements.stream().map(placement -> placement.occurrence().jour()).distinct()
                .sorted().toList();
        List<Tranche> tranches = new ArrayList<>();
        int indice = 0;
        while (indice < jours.size()) {
            LocalDate du = jours.get(indice);
            LocalDate dernier = du;
            while (indice < jours.size() && jours.get(indice).isBefore(du.plusDays(JOURS_PAR_LECTURE))) {
                dernier = jours.get(indice);
                indice++;
            }
            // Le lendemain du dernier jour : une occurrence déplacée tard le soir peut finir après minuit.
            LocalDate au = dernier.plusDays(1);
            tranches.add(new Tranche(du, au, acces.sources().controles().disponibilites()
                    .de(contexte, intervenants, du, au)));
        }
        return tranches;
    }

    private static Map<String, DisponibiliteEffective> tranche(List<Tranche> tranches, Placement placement) {
        LocalDate jour = placement.occurrence().jour();
        return tranches.stream().filter(tranche -> !jour.isBefore(tranche.du()) && !jour.isAfter(tranche.au()))
                .findFirst().orElseThrow().disponibilites();
    }
}
