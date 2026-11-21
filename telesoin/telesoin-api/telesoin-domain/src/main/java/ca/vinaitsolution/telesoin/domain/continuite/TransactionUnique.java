package ca.vinaitsolution.telesoin.domain.continuite;

import java.util.function.Supplier;

/**
 * Port d'exécution en une seule transaction (critère 5.12, ADR-0044) : un transfert de charge touche
 * plusieurs modules, et s'écrit en entier ou pas du tout — « sans perdre les tâches, rendez-vous, plans et
 * suivis associés ».
 */
public interface TransactionUnique {

    <T> T executer(Supplier<T> travail);
}
