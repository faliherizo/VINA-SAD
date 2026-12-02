package ca.vinaitsolution.telesoin.domain.communication.echanges;

/**
 * Où en est un message pour son auteur (ADR-0182) : envoyé à N destinataires, reçu par certains (la relève de leurs
 * avis l'a apporté), lu par d'autres. Une lecture vaut réception : on ne lit pas ce qu'on n'a pas reçu.
 */
public record Acheminement(int destinataires, int recus, int lus) {

    public boolean estLuDeTous() {
        return destinataires > 0 && lus == destinataires;
    }
}
