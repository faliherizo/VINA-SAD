package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import java.util.Optional;

/** Ses rôles connus ne lui permettent pas de réaliser une intervention planifiée; la nature dit tout. */
final class VerificationDeLaPermission implements VerificationDeConflit {

    @Override
    public Optional<PreuveDeConflit> verifier(Situation situation) {
        return situation.permissionTenue() ? Optional.empty() : Optional.of(PreuveDeConflit.aucune());
    }
}
