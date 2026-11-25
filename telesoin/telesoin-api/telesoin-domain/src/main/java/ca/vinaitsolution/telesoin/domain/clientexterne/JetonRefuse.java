package ca.vinaitsolution.telesoin.domain.clientexterne;

/**
 * Jeton présenté à l'API d'échange externe, valide chez l'émetteur mais que la plateforme n'admet pas (ADR-0096).
 *
 * <p>Distinct d'un refus d'autorisation : l'appelant n'est pas authentifié du tout (401). Le motif sert au journal
 * technique, sans renseignement; la réponse au client, elle, ne dit jamais lequel a joué.
 */
public class JetonRefuse extends RuntimeException {

    /** Pourquoi le jeton n'est pas admis. */
    public enum Motif {
        IDENTIFIANT_ILLISIBLE, CLIENT_INCONNU, CLIENT_REVOQUE, JETON_NON_LIE, CERTIFICAT_DIFFERENT, COMPTE_HORS_D_USAGE
    }

    private final Motif motif;

    public JetonRefuse(Motif motif) {
        super("Jeton refusé : " + motif);
        this.motif = motif;
    }

    public Motif motif() {
        return motif;
    }
}
