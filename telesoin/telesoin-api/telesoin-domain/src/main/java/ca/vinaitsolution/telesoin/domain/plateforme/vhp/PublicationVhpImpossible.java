package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

/**
 * Le manifeste n'a pas pu être publié. Destiné au journal de l'exploitation, jamais à un écran : le message dit la
 * cause, sans jeton ni secret.
 */
public class PublicationVhpImpossible extends RuntimeException {

    public PublicationVhpImpossible(String message) {
        super(message);
    }

    public PublicationVhpImpossible(String message, Throwable cause) {
        super(message, cause);
    }
}
