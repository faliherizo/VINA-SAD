package ca.vinaitsolution.telesoin.domain.cles;

/**
 * La clé maîtresse d'un établissement a été détruite (effacement cryptographique, Devis 22.4) : ce qu'elle
 * enveloppait ne se lit plus, et c'est voulu.
 */
public class CleDetruite extends RuntimeException {

    public CleDetruite(String message) {
        super(message);
    }
}
