package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Le fournisseur de signature électronique retenu pour un établissement (ADR-0093) : une donnée de configuration de
 * l'environnement, jamais une condition du code métier.
 */
@FunctionalInterface
public interface ChoixDuFournisseurDeSignature {

    /** Le code du fournisseur qui scelle les actes de cet établissement. */
    String fournisseurDe(IdentifiantEtablissement etablissement);
}
