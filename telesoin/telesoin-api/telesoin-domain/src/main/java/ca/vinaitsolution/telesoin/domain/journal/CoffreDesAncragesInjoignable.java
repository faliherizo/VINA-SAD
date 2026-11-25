package ca.vinaitsolution.telesoin.domain.journal;

/** Le coffre des témoins ne répond pas, refuse, ou n'offre pas le verrou exigé : rien n'est prouvé. */
public class CoffreDesAncragesInjoignable extends RuntimeException {

    public CoffreDesAncragesInjoignable(String message) {
        super(message);
    }

    public CoffreDesAncragesInjoignable(String message, Throwable cause) {
        super(message, cause);
    }
}
