package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.GenerateurDeSecret;
import java.security.SecureRandom;

/**
 * Aléa cryptographique pour les secrets et les codes de secours.
 *
 * <p>{@link SecureRandom} et non {@code Random} : le second est prévisible dès qu'on en observe
 * quelques tirages, ce qui suffirait à reconstituer un secret de second facteur. La distinction ne
 * se voit à aucun essai fonctionnel — les deux produisent des valeurs d'apparence quelconque.
 */
public class GenerateurDeSecretSecurise implements GenerateurDeSecret {

    /**
     * Vingt octets, soit cent soixante bits.
     *
     * <p>C'est la taille de clef que recommande la RFC 4226 pour HMAC-SHA1, et celle qu'attendent
     * les applications d'authentification. Plus court affaiblirait ; plus long produirait un
     * secret que certaines applications tronquent en silence — le facteur cesserait alors de
     * fonctionner sans que rien ne l'explique.
     */
    private static final int OCTETS_DU_SECRET = 20;

    /** Dix caractères Base32, sans ambiguïté visuelle : ces codes se recopient à la main. */
    private static final int CARACTERES_DE_SECOURS = 10;

    private static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final SecureRandom aleatoire = new SecureRandom();

    @Override
    public String secretTotp() {
        byte[] octets = new byte[OCTETS_DU_SECRET];
        aleatoire.nextBytes(octets);
        return Base32.encoder(octets);
    }

    @Override
    public String codeDeSecours() {
        StringBuilder code = new StringBuilder(CARACTERES_DE_SECOURS + 1);
        for (int rang = 0; rang < CARACTERES_DE_SECOURS; rang++) {
            // Un tiret au milieu : dix caractères d'affilée se recopient mal, et la personne les
            // lit sur un papier plié dans un portefeuille.
            if (rang == CARACTERES_DE_SECOURS / 2) {
                code.append('-');
            }
            code.append(ALPHABET.charAt(aleatoire.nextInt(ALPHABET.length())));
        }
        return code.toString();
    }
}
