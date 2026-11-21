package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** L'intervenant participe déjà à d'autres occurrences qui chevauchent celle-ci : elles, par début croissant. */
final class VerificationDuChevauchement implements VerificationDeConflit {

    @Override
    public Optional<PreuveDeConflit> verifier(Situation situation) {
        List<Intervalle> chevauchees = situation.occupations().stream()
                .filter(occupation -> occupation.chevauche(situation.periode()))
                .sorted(Comparator.comparing(Intervalle::debut)).toList();
        return chevauchees.isEmpty() ? Optional.empty() : Optional.of(PreuveDeConflit.periodes(chevauchees));
    }
}
