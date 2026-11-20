package ca.vinaitsolution.telesoin.domain.signature;

/**
 * L'acte demandé heurte l'état du document (ADR-0041) : déjà signé, étape déjà décidée, document refusé,
 * ou contenu qui n'est plus celui qui a été signé. Ce n'est pas une saisie à corriger, c'est un état à
 * relire : le point d'entrée répond 409.
 */
public class ActeDeSignatureEnConflit extends RuntimeException {

    public ActeDeSignatureEnConflit(String message) {
        super(message);
    }
}
