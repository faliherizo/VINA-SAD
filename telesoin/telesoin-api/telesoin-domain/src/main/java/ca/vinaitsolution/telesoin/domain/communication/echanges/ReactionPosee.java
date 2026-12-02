package ca.vinaitsolution.telesoin.domain.communication.echanges;

import java.util.Objects;
import java.util.UUID;

/**
 * Une réaction en vigueur : qui, sur quel message, laquelle (ADR-0182). La même posée deux fois se retire; le dépôt
 * garde chaque geste, et rend celles qui tiennent.
 */
public record ReactionPosee(UUID message, String compte, Reaction reaction) {

    public ReactionPosee {
        Objects.requireNonNull(message, "message");
        Objects.requireNonNull(compte, "compte");
        Objects.requireNonNull(reaction, "reaction");
    }
}
