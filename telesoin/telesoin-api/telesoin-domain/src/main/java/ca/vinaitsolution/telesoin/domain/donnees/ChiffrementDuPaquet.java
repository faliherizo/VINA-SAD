package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Ce que le chiffrement de l'archive a produit : la clé pour laquelle elle l'a été, et l'empreinte SHA-256 et la
 * taille du fichier chiffré effectivement remis — celles que l'organisme recalcule avant de le déchiffrer.
 */
public record ChiffrementDuPaquet(EmpreinteDeCle destinataire, Empreinte empreinte, long octets) {

    public ChiffrementDuPaquet {
        if (destinataire == null || empreinte == null || octets <= 0) {
            throw new RegleMetierViolee("refus.domaine.donnees.paquet-chiffre-porte-cle-destinataire-empreinte-taille",
                    "Un paquet chiffré porte la clé du destinataire, l'empreinte et la taille "
                    + "du fichier chiffré.");
        }
    }
}
