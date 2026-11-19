package ca.vinaitsolution.telesoin.domain.identite;

/**
 * Pourquoi un compte garde le droit de se connecter par mot de passe local (devis 18.3, 18.10).
 *
 * <p>Liste fermée : un motif libre deviendrait vite « commodité », et l'exception, la règle.
 */
public enum MotifDAccesLocal {
    /** Accès d'urgence, quand le service d'identités est indisponible (bris de glace). */
    URGENCE,
    /** Exploitation technique de la plateforme. */
    EXPLOITATION,
    /** Continuité de service pendant une transition convenue avec l'établissement. */
    CONTINUITE
}
