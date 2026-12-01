package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;

/**
 * Ce qui est connu d'un paquet avant d'en écrire le premier octet : son identifiant, l'établissement
 * dont il emporte les données, l'instant et l'auteur. Le manifeste le reprend tel quel.
 */
public record EnTeteDuPaquet(UUID identifiant, IdentifiantEtablissement etablissement, Instant produitA,
                             String produitPar) {

    public EnTeteDuPaquet {
        if (identifiant == null || etablissement == null || produitA == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.paquet-porte-identifiant-etablissement-date",
                    "Un paquet porte un identifiant, un établissement et une date.");
        }
        if (produitPar == null || produitPar.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.donnees.paquet-porte-compte-qui-demande",
                    "Un paquet porte le compte qui l'a demandé.");
        }
    }
}
