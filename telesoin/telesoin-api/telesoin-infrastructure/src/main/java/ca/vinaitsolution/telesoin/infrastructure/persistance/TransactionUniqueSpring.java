package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.continuite.TransactionUnique;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Une seule transaction de la base pour un geste qui touche plusieurs modules (ADR-0044) : les dépôts
 * appelés dedans s'y joignent, et une erreur annule tout.
 */
@Component
public class TransactionUniqueSpring implements TransactionUnique {

    private final TransactionTemplate transaction;

    public TransactionUniqueSpring(PlatformTransactionManager transactions) {
        this.transaction = new TransactionTemplate(transactions);
    }

    @Override
    public <T> T executer(Supplier<T> travail) {
        return transaction.execute(statut -> travail.get());
    }
}
