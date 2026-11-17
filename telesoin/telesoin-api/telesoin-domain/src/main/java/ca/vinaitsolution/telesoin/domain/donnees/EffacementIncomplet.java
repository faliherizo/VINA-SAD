package ca.vinaitsolution.telesoin.domain.donnees;

/**
 * Le recomptage a encore trouvé des lignes après l'effacement.
 *
 * <p>Levée avant toute inscription au journal : l'effacement est alors annulé en entier, et rien
 * n'atteste une destruction qui n'a pas eu lieu. C'est un incident d'exploitation, non une saisie à
 * corriger.
 */
public class EffacementIncomplet extends RuntimeException {

    public EffacementIncomplet(String message) {
        super(message);
    }
}
