package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import java.util.Optional;

/**
 * Une consigne de sécurité en vigueur exige deux intervenants, et l'occurrence n'en aurait qu'un (critère 3.5,
 * ADR-0055) : les consignes en cause, en clair.
 */
final class VerificationDeLEffectif implements VerificationDeConflit {

    @Override
    public Optional<PreuveDeConflit> verifier(Situation situation) {
        Effectif effectif = situation.effectif();
        return effectif.estInsuffisant()
                ? Optional.of(PreuveDeConflit.consignes(effectif.consignesExigeantDeux())) : Optional.empty();
    }
}
