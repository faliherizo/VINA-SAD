package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.GenerateurDeMotsDePasse;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import java.security.SecureRandom;
import java.util.random.RandomGenerator;

/**
 * Mots de passe de lecture tirés d'un aléa cryptographique (critère 11.3, ADR-0098) : 32 caractères pris parmi
 * 57 lettres et chiffres sans ambiguïté de lecture (ni 0/O, ni 1/l/I), soit environ 186 bits — on le recopie une fois,
 * on ne le retient pas.
 */
public class GenerateurDeMotsDePasseAleatoires implements GenerateurDeMotsDePasse {

    static final String ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789";
    static final int LONGUEUR = 32;

    private final RandomGenerator alea;

    public GenerateurDeMotsDePasseAleatoires() {
        this(new SecureRandom());
    }

    GenerateurDeMotsDePasseAleatoires(RandomGenerator alea) {
        this.alea = alea;
    }

    @Override
    public MotDePasseDeLecture generer() {
        StringBuilder motDePasse = new StringBuilder(LONGUEUR);
        for (int rang = 0; rang < LONGUEUR; rang++) {
            motDePasse.append(ALPHABET.charAt(alea.nextInt(ALPHABET.length())));
        }
        return new MotDePasseDeLecture(motDePasse.toString());
    }
}
