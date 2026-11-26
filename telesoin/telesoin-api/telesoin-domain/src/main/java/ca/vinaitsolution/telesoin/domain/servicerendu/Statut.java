package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;

/** Un statut de réalisation : la valeur du référentiel choisie et la nature qu'elle déclare (critère 7.2). */
public record Statut(IdentifiantValeur valeur, NatureDeRealisation nature) {

    public Statut {
        if (valeur == null || nature == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.dites-advenu-service-choisissez-son-statut",
                    "Dites ce qu'il est advenu du service : choisissez son statut.");
        }
    }
}
