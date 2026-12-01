package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Règles de signature — la matrice des signatures de l'établissement —, versionnées et datées par type de document
 * et par déclinaison (Liquibase 087 et 212, ADR-0041, ADR-0173), en ajout seul : une version publiée ne se modifie
 * ni ne se retire.
 */
public interface DepotReglesDeSignature {

    /**
     * Publie une version, avec les étapes de son circuit. Deux publications concurrentes au même rang ne passent pas
     * toutes deux.
     */
    void publier(RegleDeSignature regle);

    /** Les versions de la règle de ce type et de cette déclinaison dans l'établissement. */
    ReglesDeSignature regles(IdentifiantEtablissement etablissement, TypeDeDocument type, Declinaison declinaison);

    /** Les versions de la règle générale de ce type dans l'établissement. */
    default ReglesDeSignature regles(IdentifiantEtablissement etablissement, TypeDeDocument type) {
        return regles(etablissement, type, Declinaison.GENERALE);
    }
}
