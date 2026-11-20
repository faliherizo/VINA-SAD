package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.Comparator;

/**
 * Les contrôles faits à l'assignation d'un intervenant à une occurrence (critère 5.3 du Devis, ADR-0040),
 * en fonction pure : chevauchement avec ses autres occurrences, indisponibilité selon son horaire et ses
 * absences (lot E1), compétence manquante, permission manquante. Chaque conflit reçoit la gravité que
 * l'établissement a fixée pour sa nature.
 *
 * <p>Puis la décision : un conflit bloquant refuse l'assignation; des avertissements la laissent passer
 * si quelqu'un les accepte avec un motif — qui est consigné avec eux.
 */
public final class ControleDeLAssignation {

    private ControleDeLAssignation() {
    }

    /**
     * Ce que l'on sait de l'intervenant au moment de l'assigner.
     *
     * @param occupations     les périodes de ses autres occurrences actives
     * @param disponibilite   sa disponibilité effective sur les jours que touche l'occurrence
     * @param detenues        ses compétences reconnues
     * @param requises        celles que l'intervention requiert
     * @param permissionTenue vrai si ses rôles lui permettent de réaliser une intervention planifiée
     */
    public record Situation(String intervenant, Intervalle periode, List<Intervalle> occupations,
                            DisponibiliteEffective disponibilite, Set<IdentifiantValeur> detenues,
                            Set<IdentifiantValeur> requises, boolean permissionTenue) {

        public Situation {
            occupations = List.copyOf(occupations);
            detenues = Set.copyOf(detenues);
            requises = Set.copyOf(requises);
        }
    }

    /** Les conflits de cette assignation, dans l'ordre des natures; aucun si elle est compatible. */
    public static List<Conflit> controler(Situation situation, RegleDesConflits regle) {
        List<Conflit> conflits = new ArrayList<>();
        String qui = situation.intervenant();
        List<Intervalle> chevauchees = situation.occupations().stream()
                .filter(occupation -> occupation.chevauche(situation.periode()))
                .sorted(Comparator.comparing(Intervalle::debut)).toList();
        if (!chevauchees.isEmpty()) {
            conflits.add(conflit(qui, NatureDeConflit.CHEVAUCHEMENT, regle, chevauchees, Set.of()));
        }
        if (!situation.disponibilite().couvre(situation.periode())) {
            conflits.add(conflit(qui, NatureDeConflit.INDISPONIBILITE, regle,
                    situation.disponibilite().manquesSur(situation.periode()), Set.of()));
        }
        Set<IdentifiantValeur> manquantes = new TreeSet<>(Comparator.comparing(IdentifiantValeur::valeur));
        manquantes.addAll(situation.requises());
        manquantes.removeAll(situation.detenues());
        if (!manquantes.isEmpty()) {
            conflits.add(conflit(qui, NatureDeConflit.COMPETENCE_MANQUANTE, regle, List.of(), manquantes));
        }
        if (!situation.permissionTenue()) {
            conflits.add(conflit(qui, NatureDeConflit.PERMISSION_MANQUANTE, regle, List.of(), Set.of()));
        }
        return List.copyOf(conflits);
    }

    /**
     * La décision sur l'ensemble des conflits d'une assignation : les avertissements acceptés, à consigner.
     *
     * @throws AssignationEnConflit si un conflit bloque, ou si des avertissements n'ont pas de motif
     */
    public static List<Conflit> trancher(List<Conflit> conflits, String motifDAcceptation) {
        if (conflits.stream().anyMatch(Conflit::estBloquant)) {
            throw new AssignationEnConflit(conflits, true);
        }
        if (!conflits.isEmpty() && (motifDAcceptation == null || motifDAcceptation.isBlank())) {
            throw new AssignationEnConflit(conflits, false);
        }
        return List.copyOf(conflits);
    }

    private static Conflit conflit(String intervenant, NatureDeConflit nature, RegleDesConflits regle,
                                   List<Intervalle> periodes, Set<IdentifiantValeur> competences) {
        return new Conflit(intervenant, nature, regle.gravite(nature), periodes, competences);
    }
}
