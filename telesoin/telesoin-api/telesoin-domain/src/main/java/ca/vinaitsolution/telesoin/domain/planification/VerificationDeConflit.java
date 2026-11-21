package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import java.util.Optional;

/**
 * Ce qu'une nature de conflit vérifie sur la situation d'une assignation (critère 5.3, ADR-0040 et ADR-0055).
 * Chaque {@link NatureDeConflit} porte la sienne : un nouveau contrôle s'ajoute par une nature et sa
 * vérification, sans toucher aux autres ni au contrôle qui les enchaîne.
 */
@FunctionalInterface
public interface VerificationDeConflit {

    /** La preuve du conflit dans cette situation, ou rien si l'assignation est compatible sur ce point. */
    Optional<PreuveDeConflit> verifier(Situation situation);
}
