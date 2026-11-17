package ca.vinaitsolution.telesoin.domain.partage;

/** Violation d'une invariante métier. Jamais un code d'erreur, jamais un {@code null} silencieux. */
public class RegleMetierViolee extends RuntimeException {
    public RegleMetierViolee(String message) {
        super(message);
    }
}
