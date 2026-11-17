package ca.vinaitsolution.telesoin.domain.journal;

/**
 * Port du calcul d'empreinte (ADR-0013 : SHA-256).
 *
 * <p>Injecté plutôt qu'appelé : l'algorithme est un choix d'infrastructure, qui peut évoluer sans
 * que la règle de chaînage change, et le domaine reste éprouvable sans fournisseur cryptographique.
 */
@FunctionalInterface
public interface FonctionDEmpreinte {

    Empreinte calculer(String formeCanonique);
}
