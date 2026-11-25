package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Port du scellement d'une signature de l'usager (ADR-0103) : l'empreinte du récapitulatif signé, scellée par le
 * fournisseur de signature électronique de l'établissement (ADR-0093 : VinaSign en mode « empreinte », ou la signature
 * authentifiée interne). Seule l'empreinte lui est transmise. Un fournisseur injoignable lève
 * {@code SignatureElectroniqueIndisponible} : rien n'est confirmé sans son sceau.
 */
@FunctionalInterface
public interface ScellementDesPreuves {

    /** Le sceau du fournisseur de l'établissement sur cette empreinte SHA-256 hexadécimale. */
    SceauDeLaPreuve sceller(IdentifiantEtablissement etablissement, String empreinte);
}
