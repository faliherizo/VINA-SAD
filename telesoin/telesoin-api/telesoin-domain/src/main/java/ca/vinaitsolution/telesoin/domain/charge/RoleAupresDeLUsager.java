package ca.vinaitsolution.telesoin.domain.charge;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;

/**
 * Le rôle d'un intervenant auprès de l'usager attribué : la valeur du référentiel « role-aupres-de-l-usager »
 * et ce qu'elle déclare. Un rôle exclusif ne se partage pas : un seul intervenant le tient à la fois.
 */
public record RoleAupresDeLUsager(IdentifiantValeur valeur, boolean exclusif) {

    public RoleAupresDeLUsager {
        if (valeur == null) {
            throw new RegleMetierViolee("refus.domaine.charge.dites-quel-titre-usager-attribue-choisissez-role",
                    "Dites à quel titre l'usager est attribué : choisissez le rôle de l'intervenant.");
        }
    }
}
