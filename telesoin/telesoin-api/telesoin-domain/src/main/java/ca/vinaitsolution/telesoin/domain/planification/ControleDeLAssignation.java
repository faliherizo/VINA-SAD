package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

/**
 * Les contrôles faits à l'assignation d'un intervenant à une occurrence (critère 5.3 du Devis, ADR-0040),
 * en fonction pure : chevauchement avec ses autres occurrences, indisponibilité selon son horaire et ses
 * absences (lot E1), compétence manquante, permission manquante, consigne de sécurité qui exige deux
 * intervenants (ADR-0055). Chaque nature porte sa vérification; chaque conflit reçoit la gravité que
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
     * @param effectif        les intervenants de l'occurrence après l'assignation, et les consignes qui en
     *                        exigent deux
     */
    public record Situation(String intervenant, Intervalle periode, List<Intervalle> occupations,
                            DisponibiliteEffective disponibilite, Set<IdentifiantValeur> detenues,
                            Set<IdentifiantValeur> requises, boolean permissionTenue, Effectif effectif) {

        public Situation {
            occupations = List.copyOf(occupations);
            detenues = Set.copyOf(detenues);
            requises = Set.copyOf(requises);
            effectif = effectif == null ? Effectif.seul() : effectif;
        }
    }

    /** Les conflits de cette assignation, dans l'ordre des natures; aucun si elle est compatible. */
    public static List<Conflit> controler(Situation situation, RegleDesConflits regle) {
        return Arrays.stream(NatureDeConflit.values())
                .flatMap(nature -> nature.verification().verifier(situation).stream()
                        .map(preuve -> Conflit.prouve(situation.intervenant(), nature, regle.gravite(nature), preuve)))
                .toList();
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
}
