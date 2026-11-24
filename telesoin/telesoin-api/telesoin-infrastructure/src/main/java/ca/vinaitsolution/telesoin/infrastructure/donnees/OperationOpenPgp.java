package ca.vinaitsolution.telesoin.infrastructure.donnees;

import java.io.IOException;
import java.io.UncheckedIOException;
import org.bouncycastle.openpgp.PGPException;

/**
 * Une opération Bouncy Castle et ses deux exceptions vérifiées, rendues non vérifiées en un seul endroit.
 *
 * <p>Un seul rattrapage pour tout le chiffrement : chaque appel le traverse, et un essai l'atteint en passant une
 * opération qui échoue, plutôt que d'en semer un par appel qu'aucun essai ne saurait provoquer.
 */
@FunctionalInterface
interface OperationOpenPgp<T> {

    T executer() throws IOException, PGPException;

    static <T> T sansExceptionVerifiee(OperationOpenPgp<T> operation) {
        try {
            return operation.executer();
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        } catch (PGPException echec) {
            throw new IllegalStateException("Chiffrement OpenPGP impossible : " + echec.getMessage(), echec);
        }
    }
}
