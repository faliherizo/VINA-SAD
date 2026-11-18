package ca.vinaitsolution.telesoin.domain.alerte;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.List;

/**
 * Instantané de l'état d'une alerte, utilisé uniquement pour la reconstitution depuis la
 * persistance. Regroupé en objet valeur pour ne pas étaler une douzaine de paramètres sur la
 * fabrique de reconstitution.
 */
public record EtatPersisteAlerte(
        EtatAlerte etat,
        String intervenantResponsable,
        IdentifiantValeur disposition,
        boolean fauxPositif,
        Instant consulteeA,
        Instant priseEnChargeA,
        Instant fermeeA,
        List<TransitionAlerte> transitions) {

    public EtatPersisteAlerte {
        transitions = transitions == null ? List.of() : List.copyOf(transitions);
    }
}
