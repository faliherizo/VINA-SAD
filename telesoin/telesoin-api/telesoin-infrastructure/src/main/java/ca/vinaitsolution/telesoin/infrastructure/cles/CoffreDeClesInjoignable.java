package ca.vinaitsolution.telesoin.infrastructure.cles;

/**
 * Le coffre de clés auto-hébergé ne répond pas, ou refuse ce que le contrat du port ne prévoit pas (connexion AppRole
 * refusée, statut inattendu, réponse illisible). Distincte de {@code CleDetruite} : une clé détruite est un état voulu,
 * ceci est une panne d'exploitation (ADR-0161).
 */
public class CoffreDeClesInjoignable extends IllegalStateException {

    public CoffreDeClesInjoignable(String message) {
        super(message);
    }

    public CoffreDeClesInjoignable(String message, Throwable cause) {
        super(message, cause);
    }
}
