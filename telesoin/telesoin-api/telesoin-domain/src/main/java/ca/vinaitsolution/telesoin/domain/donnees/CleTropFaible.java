package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Clé du destinataire refusée : son algorithme n'est pas retenu, ou sa taille est trop faible (ADR-0083). */
public class CleTropFaible extends RegleMetierViolee {

    public CleTropFaible(String message) {
        super(message);
    }
}
