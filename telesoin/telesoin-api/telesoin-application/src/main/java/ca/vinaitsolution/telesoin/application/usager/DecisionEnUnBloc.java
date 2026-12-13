package ca.vinaitsolution.telesoin.application.usager;

import java.util.function.Supplier;

/**
 * Port propre au module usager pour tenir une décision sur un doublon et ses conséquences en une seule écriture
 * (US-647) : le module usager ne dépend pas du module planification, qui possède la transaction unique de la
 * continuité; la configuration branche ici la même mécanique.
 */
public interface DecisionEnUnBloc {

    <T> T executer(Supplier<T> travail);
}
