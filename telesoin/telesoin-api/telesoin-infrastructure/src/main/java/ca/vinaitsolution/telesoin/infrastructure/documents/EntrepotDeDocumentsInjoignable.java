package ca.vinaitsolution.telesoin.infrastructure.documents;

/**
 * Le stockage objet des documents ne répond pas, ou refuse ce que le contrat du port ne prévoit pas (accès refusé,
 * seau absent ou versionné, réponse illisible) : une panne d'exploitation, distincte d'un contenu introuvable
 * (ADR-0161).
 */
public class EntrepotDeDocumentsInjoignable extends IllegalStateException {

    public EntrepotDeDocumentsInjoignable(String message) {
        super(message);
    }

    public EntrepotDeDocumentsInjoignable(String message, Throwable cause) {
        super(message, cause);
    }
}
