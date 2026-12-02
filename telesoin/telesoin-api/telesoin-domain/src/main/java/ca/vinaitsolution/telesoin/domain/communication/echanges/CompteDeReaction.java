package ca.vinaitsolution.telesoin.domain.communication.echanges;

/** Le compte d'une réaction sur un message, et si le lecteur est de ceux qui l'ont posée. */
public record CompteDeReaction(Reaction reaction, int nombre, boolean parMoi) {
}
