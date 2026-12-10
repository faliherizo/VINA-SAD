package ca.vinaitsolution.telesoin.domain.libelle;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Critère 1.2 (ADR-0087) — une surcharge de libellé viole une règle : elle est refusée, rien n'est écrit. */
public class LibelleInvalide extends RegleMetierViolee {
    /** Un refus traduisible (critère 1.2, ADR-0123) : sa clé, son gabarit français et les données citées. */
    public LibelleInvalide(String cle, String gabarit, ParametreDeRefus... parametres) {
        super(cle, gabarit, parametres);
    }
}
