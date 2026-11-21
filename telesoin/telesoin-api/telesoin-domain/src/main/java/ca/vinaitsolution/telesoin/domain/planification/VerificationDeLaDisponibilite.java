package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import java.util.Optional;

/** L'occurrence sort de son temps disponible (horaire, pause, absence) : les moments qui manquent. */
final class VerificationDeLaDisponibilite implements VerificationDeConflit {

    @Override
    public Optional<PreuveDeConflit> verifier(Situation situation) {
        if (situation.disponibilite().couvre(situation.periode())) {
            return Optional.empty();
        }
        return Optional.of(PreuveDeConflit.periodes(situation.disponibilite().manquesSur(situation.periode())));
    }
}
