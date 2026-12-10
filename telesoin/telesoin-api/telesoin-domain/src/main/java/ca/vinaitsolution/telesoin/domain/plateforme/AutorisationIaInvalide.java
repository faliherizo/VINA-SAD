package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** Une autorisation d'utiliser l'IA, ou une décision de l'organisme à son sujet, est incomplète ou incohérente. */
public class AutorisationIaInvalide extends RegleMetierViolee {
    /** Un refus traduisible (critère 1.2, ADR-0123) : sa clé, son gabarit français et les données citées. */
    public AutorisationIaInvalide(String cle, String gabarit, ParametreDeRefus... parametres) {
        super(cle, gabarit, parametres);
    }
}
