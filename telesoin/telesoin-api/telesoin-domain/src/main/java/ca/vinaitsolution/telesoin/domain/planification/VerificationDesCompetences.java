package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.planification.ControleDeLAssignation.Situation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * L'intervention requiert des compétences que l'intervenant ne détient pas : celles-là. Une compétence reconnue mais
 * échue n'est pas manquante : {@link VerificationDesCompetencesEchues} la relève (US-582).
 */
final class VerificationDesCompetences implements VerificationDeConflit {

    @Override
    public Optional<PreuveDeConflit> verifier(Situation situation) {
        Set<IdentifiantValeur> manquantes = new HashSet<>(situation.requises());
        manquantes.removeAll(situation.detenues());
        manquantes.removeAll(situation.echues());
        return manquantes.isEmpty() ? Optional.empty() : Optional.of(PreuveDeConflit.competences(manquantes));
    }
}
