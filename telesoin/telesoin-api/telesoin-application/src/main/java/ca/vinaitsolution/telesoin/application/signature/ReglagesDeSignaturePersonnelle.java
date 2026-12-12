package ca.vinaitsolution.telesoin.application.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Le réglage de la signature personnelle chez un fournisseur nommé (US-636, ADR-0242) : le niveau exigé de
 * l'établissement et l'origine de l'interface de ce fournisseur, quand c'est le paramètre, et non la configuration,
 * qui retient le fournisseur.
 */
@FunctionalInterface
public interface ReglagesDeSignaturePersonnelle {

    ReglageDeSignaturePersonnelle chez(IdentifiantEtablissement etablissement, String fournisseur);
}
