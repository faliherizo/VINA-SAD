package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Clé du destinataire refusée : son algorithme n'est pas retenu, ou sa taille est trop faible (ADR-0083). */
public class CleTropFaible extends RegleMetierViolee {

    /** Un refus traduisible (critère 1.2, ADR-0123) : sa clé, son gabarit français et les données citées. */
    public CleTropFaible(String cle, String gabarit, ParametreDeRefus... parametres) {
        super(cle, gabarit, parametres);
    }
}
