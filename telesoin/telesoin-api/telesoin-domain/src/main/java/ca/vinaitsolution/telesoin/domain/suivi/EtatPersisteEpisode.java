package ca.vinaitsolution.telesoin.domain.suivi;

import java.time.Instant;
import java.util.List;

/** Instantané de l'état d'un épisode de suivi, pour la reconstitution depuis la persistance. */
public record EtatPersisteEpisode(
        EtatSuivi etat,
        Instant activeA,
        Instant clotureA,
        List<TransitionSuivi> transitions) {

    public EtatPersisteEpisode {
        transitions = transitions == null ? List.of() : List.copyOf(transitions);
    }
}
