package ca.vinaitsolution.telesoin.domain.communication.echanges;

import java.time.Instant;
import java.util.Objects;

/**
 * Un message supprimé : par qui, quand (ADR-0182). Le message garde sa place dans le fil, « supprimé par … le … »; son
 * texte, ses pièces et ses réactions ne se servent plus. Le geste reste au journal, jamais le texte.
 *
 * @param par le compte qui a supprimé : l'auteur, ou un modérateur du groupe
 * @param le l'instant de la suppression
 */
public record Suppression(String par, Instant le) {

    public Suppression {
        Objects.requireNonNull(par, "par");
        Objects.requireNonNull(le, "le");
    }
}
