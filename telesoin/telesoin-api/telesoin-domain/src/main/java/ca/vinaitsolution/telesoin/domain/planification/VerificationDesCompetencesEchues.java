package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * L'intervention requiert des compétences que l'intervenant détient, mais échues au jour de l'occurrence (US-582) :
 * celles-là. Elles ne sont pas « manquantes » — reconnues, elles attendent un renouvellement —, et l'établissement
 * règle à part ce que leur échéance provoque.
 */
final class VerificationDesCompetencesEchues implements VerificationDeConflit {

    @Override
    public Optional<PreuveDeConflit> verifier(Situation situation) {
        Set<IdentifiantValeur> echues = new HashSet<>(situation.requises());
        echues.retainAll(situation.echues());
        return echues.isEmpty() ? Optional.empty() : Optional.of(PreuveDeConflit.competences(echues));
    }
}
