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
 * absences (lot E1), compétence manquante ou échue (US-582), permission manquante, consigne de sécurité qui exige
 * deux intervenants (ADR-0055), règle de travail franchie (US-583). Chaque nature porte sa vérification; chaque
 * conflit reçoit la gravité que l'établissement a fixée pour sa nature.
 *
 * <p>Puis la décision : un conflit bloquant refuse l'assignation, sauf dérogation d'un profil autorisé (US-585);
 * des avertissements la laissent passer si quelqu'un les accepte avec un motif — qui est consigné avec eux.
 */
public final class ControleDeLAssignation {

    private ControleDeLAssignation() {
    }

    /**
     * Ce que l'on sait de l'intervenant au moment de l'assigner.
     *
     * @param occupations     les périodes de ses autres occurrences actives
     * @param disponibilite   sa disponibilité effective sur les jours que touche l'occurrence
     * @param detenues        ses compétences reconnues et valides au jour de l'occurrence
     * @param requises        celles que l'intervention requiert
     * @param permissionTenue vrai si ses rôles lui permettent de réaliser une intervention planifiée
     * @param effectif        les intervenants de l'occurrence après l'assignation, et les consignes qui en
     *                        exigent deux
     * @param echues          ses compétences reconnues mais échues au jour de l'occurrence (US-582)
     * @param travail         ses autres périodes de travail autour de l'occurrence, et les règles de travail du lieu
     *                        (US-583)
     */
    public record Situation(String intervenant, Intervalle periode, List<Intervalle> occupations,
                            DisponibiliteEffective disponibilite, Set<IdentifiantValeur> detenues,
                            Set<IdentifiantValeur> requises, boolean permissionTenue, Effectif effectif,
                            Set<IdentifiantValeur> echues, TempsDeTravail travail) {

        public Situation {
            occupations = List.copyOf(occupations);
            detenues = Set.copyOf(detenues);
            requises = Set.copyOf(requises);
            effectif = effectif == null ? Effectif.seul() : effectif;
            echues = echues == null ? Set.of() : Set.copyOf(echues);
            travail = travail == null ? TempsDeTravail.sansRegle() : travail;
        }

        /** Une situation sans règle de travail à contrôler. */
        public Situation(String intervenant, Intervalle periode, List<Intervalle> occupations,
                         DisponibiliteEffective disponibilite, Set<IdentifiantValeur> detenues,
                         Set<IdentifiantValeur> requises, boolean permissionTenue, Effectif effectif,
                         Set<IdentifiantValeur> echues) {
            this(intervenant, periode, occupations, disponibilite, detenues, requises, permissionTenue, effectif,
                    echues, TempsDeTravail.sansRegle());
        }

        /** Une situation où aucune compétence détenue n'est échue. */
        public Situation(String intervenant, Intervalle periode, List<Intervalle> occupations,
                         DisponibiliteEffective disponibilite, Set<IdentifiantValeur> detenues,
                         Set<IdentifiantValeur> requises, boolean permissionTenue, Effectif effectif) {
            this(intervenant, periode, occupations, disponibilite, detenues, requises, permissionTenue, effectif,
                    Set.of(), TempsDeTravail.sansRegle());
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
     * La décision sur l'ensemble des conflits d'une assignation, sans dérogation : les avertissements acceptés.
     *
     * @throws AssignationEnConflit si un conflit bloque, ou si des avertissements n'ont pas de motif
     */
    public static List<Conflit> trancher(List<Conflit> conflits, String motifDAcceptation) {
        return trancherSelon(conflits, AcceptationDesConflits.motif(motifDAcceptation));
    }

    /**
     * La décision sur l'ensemble des conflits d'une assignation (US-585) : les conflits acceptés, à consigner. Un
     * conflit bloquant n'est levé que par une dérogation demandée, permise et motivée; il est alors rendu avec sa
     * gravité, pour que la trace dise qu'on a dérogé à la règle et non seulement accepté un avertissement.
     *
     * @throws AssignationEnConflit si un conflit bloque sans dérogation, ou si des conflits n'ont pas de motif; le
     *                              refus dit si la personne pourrait déroger
     */
    public static List<Conflit> trancherSelon(List<Conflit> conflits, AcceptationDesConflits acceptation) {
        boolean bloque = conflits.stream().anyMatch(Conflit::estBloquant);
        if (bloque && !acceptation.leveLesBlocages()) {
            throw new AssignationEnConflit(conflits, true, acceptation.derogationPermise());
        }
        if (!conflits.isEmpty() && !acceptation.aUnMotif()) {
            throw new AssignationEnConflit(conflits, false, false);
        }
        return List.copyOf(conflits);
    }
}
