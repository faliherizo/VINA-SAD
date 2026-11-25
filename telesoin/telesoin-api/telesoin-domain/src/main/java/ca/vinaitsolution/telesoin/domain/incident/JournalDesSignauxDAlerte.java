package ca.vinaitsolution.telesoin.domain.incident;

/**
 * Port d'écriture du registre des incidents (ADR-0100) : chaque signal reçu de la supervision, en ajout seul.
 *
 * <p>Contrat, commun à toute réalisation : un signal déjà consigné — même empreinte, même début, même état — n'est
 * pas consigné deux fois (la supervision répète ses notifications tant qu'une alerte dure) et la méthode rend
 * {@code false}; rien ne se modifie ni ne s'efface.
 */
public interface JournalDesSignauxDAlerte {

    /** Consigne le signal; {@code true} s'il est nouveau, {@code false} s'il l'était déjà. */
    boolean consigner(SignalDAlerte signal);
}
