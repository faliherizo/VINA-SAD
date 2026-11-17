package ca.vinaitsolution.telesoin.domain.partage;

/** Ressource inexistante, ou invisible depuis le contexte d'autorisation courant. */
public class RessourceIntrouvable extends RuntimeException {
    public RessourceIntrouvable(String message) {
        super(message);
    }
}
