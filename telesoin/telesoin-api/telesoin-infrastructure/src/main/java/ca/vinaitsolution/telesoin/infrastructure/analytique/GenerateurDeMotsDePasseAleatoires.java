package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.GenerateurDeMotsDePasse;
import ca.vinaitsolution.telesoin.domain.analytique.MotDePasseDeLecture;
import java.security.SecureRandom;
import java.util.random.RandomGenerator;

/**
 * Mots de passe de lecture tirés d'un aléa cryptographique (critère 11.3, ADR-0098) : 32 caractères pris parmi
 * 57 lettres et chiffres sans ambiguïté de lecture (ni 0/O, ni 1/l/I), soit environ 181 bits — on le recopie une fois,
 * on ne le retient pas.
 *
 * <p>Les trois derniers caractères sont pris l'un parmi les majuscules, l'un parmi les minuscules, l'un parmi les
 * chiffres (US-609-f, ADR-0227) : SQL Server impose aux utilisateurs contenus la règle de complexité de Windows (trois
 * catégories sur quatre), qu'un tirage libre manquerait environ une fois sur cent vingt (aucun chiffre parmi 32).
 */
public class GenerateurDeMotsDePasseAleatoires implements GenerateurDeMotsDePasse {

    static final String MAJUSCULES = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    static final String MINUSCULES = "abcdefghijkmnopqrstuvwxyz";
    static final String CHIFFRES = "23456789";
    static final String ALPHABET = MAJUSCULES + MINUSCULES + CHIFFRES;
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
        for (int rang = 0; rang < LONGUEUR - 3; rang++) {
            motDePasse.append(tirer(ALPHABET));
        }
        motDePasse.append(tirer(MAJUSCULES)).append(tirer(MINUSCULES)).append(tirer(CHIFFRES));
        return new MotDePasseDeLecture(motDePasse.toString());
    }

    private char tirer(String parmi) {
        return parmi.charAt(alea.nextInt(parmi.length()));
    }
}
