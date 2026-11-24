package ca.vinaitsolution.telesoin.application.signature;

/**
 * Consigne un acte de signature et son sceau comme un tout (ADR-0093) : sans cela, une panne entre les deux laisserait
 * un acte sans sceau. L'implantation est une transaction de la base; les essais l'exécutent tout simplement.
 */
@FunctionalInterface
public interface UniteDeSignature {

    void executer(Runnable travail);
}
