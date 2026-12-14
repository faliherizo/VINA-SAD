package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Objects;
import java.util.function.IntSupplier;
import java.util.function.LongSupplier;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Incrément atomique d'un compteur en base, en JPQL portable (US-609-h13, ADR-0267) : ce que faisait un upsert
 * « incrémenter et renvoyer » écrit dans la langue de chaque SGBD.
 *
 * <p>Dans une seule transaction — celle de l'appelant s'il en a une, sinon la sienne :
 * <ol>
 *   <li>{@code update … set n = n + 1} sur la ligne du compteur, sous son verrou jusqu'à la fin de la transaction; si
 *       elle existe, la lecture qui suit rend la valeur que cet incrément a écrite, et nulle autre : deux appels
 *       simultanés s'attendent sur ce verrou et obtiennent 1 et 2, jamais 1 et 1;</li>
 *   <li>sinon {@code insert … on conflict do nothing} crée la ligne à 1. Deux créations simultanées : PostgreSQL fait
 *       attendre la seconde puis ne l'insère pas; sur SQL Server et Oracle, Hibernate compte le refus de la clé pour
 *       zéro ligne, sans annuler la transaction (une ligne {@code ERROR} au journal);</li>
 *   <li>la création perdue, l'incrément se rejoue sur la ligne gagnante, désormais visible (lecture validée).</li>
 * </ol>
 */
final class IncrementSousConcurrence {

    /** Une ligne créée puis effacée entre deux essais (fenêtre oubliée) se recrée; trois essais suffisent. */
    static final int ESSAIS = 3;

    private final TransactionTemplate transaction;

    IncrementSousConcurrence(PlatformTransactionManager transactions) {
        this.transaction = new TransactionTemplate(Objects.requireNonNull(transactions, "transactions"));
    }

    /**
     * @param incrementer incrémente la ligne; 1 si elle existe, 0 sinon
     * @param lire        la valeur de la ligne, dans la même transaction
     * @param creer       crée la ligne à 1, sauf si une autre transaction vient de la créer; 1 si créée, 0 sinon
     * @return la valeur que cet appel a écrite
     */
    long executer(IntSupplier incrementer, LongSupplier lire, IntSupplier creer) {
        Long valeur = transaction.execute(etat -> {
            for (int essai = 0; essai < ESSAIS; essai++) {
                if (incrementer.getAsInt() == 1) {
                    return lire.getAsLong();
                }
                if (creer.getAsInt() == 1) {
                    return 1L;
                }
            }
            throw new IllegalStateException("Compteur ni incrémenté ni créé après " + ESSAIS + " essais.");
        });
        return Objects.requireNonNull(valeur, "valeur du compteur");
    }
}
