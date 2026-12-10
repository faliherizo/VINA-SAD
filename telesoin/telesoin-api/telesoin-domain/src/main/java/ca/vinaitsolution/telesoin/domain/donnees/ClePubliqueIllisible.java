package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le texte reçu n'est pas une clé publique OpenPGP utilisable pour chiffrer : illisible, clé privée, clé révoquée
 * ou expirée, ou sans sous-clé de chiffrement. Le message dit quoi corriger.
 */
public class ClePubliqueIllisible extends RegleMetierViolee {

    /** Un refus traduisible (critère 1.2, ADR-0123) : sa clé, son gabarit français et les données citées. */
    public ClePubliqueIllisible(String cle, String gabarit, ParametreDeRefus... parametres) {
        super(cle, gabarit, parametres);
    }
}
