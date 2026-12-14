package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;

/**
 * Le fournisseur d'identité citoyenne n'atteste pas le niveau de garantie que l'établissement exige (US-649,
 * ADR-0264; devis 18.4). La personne est bien authentifiée chez lui : le lui dire ne renseigne sur aucun compte, et lui
 * indique la voie qui reste, le mot de passe.
 */
public class GarantieDIdentiteInsuffisante extends AccesRefuse {

    public GarantieDIdentiteInsuffisante() {
        super("refus.domaine.identite.garantie-d-identite-insuffisante",
                "Le niveau de garantie de votre identité numérique ne suffit pas pour ce service. Utilisez votre mot "
                + "de passe, ou rehaussez votre niveau de garantie auprès du service d'identité numérique.");
    }
}
