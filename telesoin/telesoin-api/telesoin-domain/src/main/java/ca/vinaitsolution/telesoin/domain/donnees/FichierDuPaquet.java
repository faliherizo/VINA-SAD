package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Un fichier d'un paquet d'export, tel que le manifeste le décrit (FONC-T07).
 *
 * <p>Le nombre de lignes et l'empreinte permettent à l'organisme de vérifier, sans le logiciel du
 * fournisseur, qu'aucun fichier n'a été tronqué ni altéré entre la remise et son usage.
 *
 * @param lignes lignes de données, hors en-tête
 */
public record FichierDuPaquet(String nom, long lignes, long octets, Empreinte empreinte) {

    public FichierDuPaquet {
        if (nom == null || nom.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.donnees.fichier-paquet-porte-nom",
                    "Un fichier du paquet porte un nom.");
        }
        if (lignes < 0 || octets < 0) {
            throw new RegleMetierViolee("refus.domaine.donnees.fichier-paquet-compte-ni-lignes-ni-octets",
                    "Un fichier du paquet ne compte ni lignes ni octets négatifs.");
        }
        if (empreinte == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.fichier-paquet-porte-empreinte",
                    "Un fichier du paquet porte son empreinte.");
        }
    }
}
