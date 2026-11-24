package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le texte reçu n'est pas une clé publique OpenPGP utilisable pour chiffrer : illisible, clé privée, clé révoquée
 * ou expirée, ou sans sous-clé de chiffrement. Le message dit quoi corriger.
 */
public class ClePubliqueIllisible extends RegleMetierViolee {

    public ClePubliqueIllisible(String message) {
        super(message);
    }
}
