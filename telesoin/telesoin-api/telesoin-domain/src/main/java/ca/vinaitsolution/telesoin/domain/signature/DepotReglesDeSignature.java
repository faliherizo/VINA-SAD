package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Règles de signature, versionnées et datées (Liquibase 087, ADR-0041), en ajout seul : une version
 * publiée ne se modifie ni ne se retire.
 */
public interface DepotReglesDeSignature {

    /** Publie une version. Deux publications concurrentes au même rang ne passent pas toutes deux. */
    void publier(RegleDeSignature regle);

    /** Les versions de la règle de ce type dans l'établissement. */
    ReglesDeSignature regles(IdentifiantEtablissement etablissement, TypeDeDocument type);
}
