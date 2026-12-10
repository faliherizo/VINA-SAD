package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** RG-103-3 — dépendance vers un module inconnu, ou cycle de dépendances. */
public class DependanceInvalide extends RegleMetierViolee {
    /** Un refus traduisible (critère 1.2, ADR-0123) : sa clé, son gabarit français et les données citées. */
    public DependanceInvalide(String cle, String gabarit, ParametreDeRefus... parametres) {
        super(cle, gabarit, parametres);
    }
}
