package ca.vinaitsolution.telesoin.application.tournee;

import java.util.function.Supplier;

/**
 * Exécute une saisie de terrain et son inscription au journal des opérations comme un tout (ADR-0050).
 *
 * <p>Sans cela, une panne entre les deux laisserait une note consignée mais non inscrite : l'appareil, qui
 * n'a pas eu de réponse, la renverrait, et elle serait consignée deux fois. L'implantation est une
 * transaction de la base; les essais l'exécutent tout simplement.
 */
@FunctionalInterface
public interface UniteDeTravail {

    <T> T executer(Supplier<T> travail);
}
